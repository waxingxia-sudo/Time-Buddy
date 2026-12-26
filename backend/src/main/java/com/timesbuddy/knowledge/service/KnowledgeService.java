package com.timesbuddy.knowledge.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.timesbuddy.agent.LlmClient;
import com.timesbuddy.common.BusinessException;
import com.timesbuddy.common.ResultCode;
import com.timesbuddy.knowledge.entity.KnowledgeChunk;
import com.timesbuddy.knowledge.entity.KnowledgeFile;
import com.timesbuddy.knowledge.mapper.KnowledgeChunkMapper;
import com.timesbuddy.knowledge.mapper.KnowledgeFileMapper;
import com.timesbuddy.security.UserContext;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * 知识库：上传（类型/大小校验 + 随机存储名防路径穿越）→ 异步解析分块 → AI 摘要（可选）→ 关键词检索问答。
 * 向量检索（Qdrant）为可选扩展，未部署时问答自动降级为关键词检索。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeService {

    private static final Set<String> ALLOWED_TYPES = Set.of("PDF", "DOCX", "PPTX");
    private static final long MAX_SIZE = 20L * 1024 * 1024;
    private static final int CHUNK_SIZE = 800;
    private static final int TOP_K = 5;

    private final KnowledgeFileMapper fileMapper;
    private final KnowledgeChunkMapper chunkMapper;
    private final FileParser fileParser;
    private final LlmClient llmClient;

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    private ExecutorService executor;

    @PostConstruct
    public void init() {
        executor = Executors.newFixedThreadPool(2, r -> {
            Thread t = new Thread(r, "knowledge-worker");
            t.setDaemon(true);
            return t;
        });
    }

    @PreDestroy
    public void destroy() {
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    // ---------- 上传 ----------

    public KnowledgeFile upload(MultipartFile multipartFile) {
        String original = multipartFile.getOriginalFilename();
        if (original == null || !original.contains(".")) {
            throw new BusinessException("文件名缺少扩展名");
        }
        String ext = original.substring(original.lastIndexOf('.') + 1).toUpperCase();
        if (!ALLOWED_TYPES.contains(ext)) {
            throw new BusinessException("仅支持 PDF / DOCX / PPTX 文件");
        }
        if (multipartFile.getSize() > MAX_SIZE) {
            throw new BusinessException("文件大小不能超过 20MB");
        }
        Long userId = UserContext.get();
        String storageName = UUID.randomUUID().toString().replace("-", "") + "." + ext.toLowerCase();
        try {
            Path dir = Paths.get(uploadDir).toAbsolutePath().normalize();
            Files.createDirectories(dir);
            Path target = dir.resolve(storageName);
            try (var in = multipartFile.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
            KnowledgeFile file = new KnowledgeFile();
            file.setUserId(userId);
            file.setFileName(truncate(original, 255));
            file.setStorageName(storageName);
            file.setFilePath(target.toString());
            file.setFileType(ext);
            file.setFileSize(multipartFile.getSize());
            file.setParseStatus(KnowledgeFile.STATUS_PENDING);
            fileMapper.insert(file);
            executor.submit(() -> parseAsync(file.getId()));
            return file;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("文件保存失败：" + e.getMessage());
        }
    }

    // ---------- 解析（异步） ----------

    private void parseAsync(Long fileId) {
        KnowledgeFile file = fileMapper.selectById(fileId);
        if (file == null) {
            return;
        }
        file.setParseStatus(KnowledgeFile.STATUS_PARSING);
        fileMapper.updateById(file);
        try {
            String text = fileParser.extract(Path.of(file.getFilePath()), file.getFileType());
            if (text == null || text.isBlank()) {
                throw new BusinessException("未提取到文本内容");
            }
            chunkMapper.delete(new LambdaQueryWrapper<KnowledgeChunk>()
                    .eq(KnowledgeChunk::getFileId, fileId));
            int index = 0;
            for (int start = 0; start < text.length(); start += CHUNK_SIZE - 100) {
                int end = Math.min(text.length(), start + CHUNK_SIZE);
                String content = normalize(text.substring(start, end));
                if (content.isBlank()) {
                    continue;
                }
                KnowledgeChunk chunk = new KnowledgeChunk();
                chunk.setFileId(fileId);
                chunk.setChunkIndex(index++);
                chunk.setContent(content);
                chunkMapper.insert(chunk);
                if (end == text.length()) {
                    break;
                }
            }
            file.setSummary(buildSummary(text, file.getFileType()));
            file.setParseStatus(KnowledgeFile.STATUS_SUCCESS);
            fileMapper.updateById(file);
            log.info("知识文件解析完成 fileId={} chunks={}", fileId, index);
        } catch (Exception e) {
            log.error("知识文件解析失败 fileId={}", fileId, e);
            file.setParseStatus(KnowledgeFile.STATUS_FAILED);
            fileMapper.updateById(file);
        }
    }

    private String buildSummary(String text, String fileType) {
        // 喂给模型足够的文本（约前 12000 字），让大纲覆盖整份 PPT/讲义而不只是开头
        String preview = text.substring(0, Math.min(12000, text.length()));
        if (!llmClient.available()) {
            return truncate(preview.replaceAll("\\s+", " "), 300) + "…（未配置大模型，此为文本开头预览）";
        }
        try {
            return llmClient.chat(
                    "你是学习资料助理。请把这份 " + fileType + " 课程资料整理成便于学生复习的结构化学习摘要，"
                            + "严格按以下四部分输出，各部分占若干行：\n"
                            + "【核心主题】一句话概括\n"
                            + "【内容大纲】按资料展开顺序列 3-6 个要点，每点一行，尽量标明对应页码或章节\n"
                            + "【关键知识点】2-5 个必会概念/公式/结论，每点一行\n"
                            + "【复习建议】1-2 句备考提示\n"
                            + "总共不超过 450 字，不要输出这四部分以外的内容。",
                    preview, false);
        } catch (Exception e) {
            log.warn("AI 摘要生成失败: {}", e.getMessage());
            return truncate(preview.replaceAll("\\s+", " "), 300) + "…（AI 摘要生成失败，此为文本开头预览）";
        }
    }

    // ---------- 查询 / 删除 ----------

    public List<KnowledgeFile> files() {
        return fileMapper.selectList(new LambdaQueryWrapper<KnowledgeFile>()
                .eq(KnowledgeFile::getUserId, UserContext.get())
                .orderByDesc(KnowledgeFile::getId));
    }

    public Map<String, Object> detail(Long fileId) {
        KnowledgeFile file = owned(fileId);
        List<KnowledgeChunk> chunks = chunkMapper.selectList(new LambdaQueryWrapper<KnowledgeChunk>()
                .eq(KnowledgeChunk::getFileId, fileId)
                .orderByAsc(KnowledgeChunk::getChunkIndex));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("file", file);
        data.put("chunks", chunks);
        return data;
    }

    public void reparse(Long fileId) {
        KnowledgeFile file = owned(fileId);
        file.setParseStatus(KnowledgeFile.STATUS_PENDING);
        fileMapper.updateById(file);
        executor.submit(() -> parseAsync(fileId));
    }

    public void delete(Long fileId) {
        KnowledgeFile file = owned(fileId);
        chunkMapper.delete(new LambdaQueryWrapper<KnowledgeChunk>()
                .eq(KnowledgeChunk::getFileId, fileId));
        fileMapper.deleteById(fileId);
        try {
            Files.deleteIfExists(Path.of(file.getFilePath()));
        } catch (Exception e) {
            log.warn("删除物理文件失败: {}", file.getFilePath());
        }
    }

    // ---------- 智能问答（关键词检索 + LLM） ----------

    public Map<String, Object> qa(Long fileId, String question) {
        if (question == null || question.isBlank()) {
            throw new BusinessException("请输入问题");
        }
        KnowledgeFile file = owned(fileId);
        if (KnowledgeFile.STATUS_PARSING.equals(file.getParseStatus())
                || KnowledgeFile.STATUS_PENDING.equals(file.getParseStatus())) {
            throw new BusinessException("文件正在解析中，请稍后再提问");
        }
        if (KnowledgeFile.STATUS_FAILED.equals(file.getParseStatus())) {
            throw new BusinessException("文件解析失败，请尝试重新解析");
        }
        List<KnowledgeChunk> chunks = chunkMapper.selectList(new LambdaQueryWrapper<KnowledgeChunk>()
                .eq(KnowledgeChunk::getFileId, fileId)
                .orderByAsc(KnowledgeChunk::getChunkIndex));
        if (chunks.isEmpty()) {
            throw new BusinessException("该文件未提取到可用文本");
        }
        List<KnowledgeChunk> top = topMatches(chunks, question);
        String context = top.stream()
                .map(c -> "[片段" + c.getChunkIndex() + "] " + c.getContent())
                .collect(Collectors.joining("\n\n"));
        if (!llmClient.available()) {
            throw new BusinessException("大模型服务未配置（缺少 DEEPSEEK_API_KEY），智能问答暂不可用。"
                    + "已为你找到 " + top.size() + " 个相关片段。");
        }
        String answer = llmClient.chat(
                "你是课程资料问答助手。只依据给定资料片段回答问题；资料中没有的内容要明确说"
                        + "\"资料中未提及\"；引用信息时标注片段编号，如 [片段2]。回答控制在 300 字以内。",
                "资料片段：\n" + context + "\n\n问题：" + question, false);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("answer", answer);
        data.put("refs", top.stream().map(c -> Map.of(
                "chunkIndex", c.getChunkIndex(),
                "preview", truncate(c.getContent().replaceAll("\\s+", " "), 120))).toList());
        return data;
    }

    /** 简易关键词打分检索：向量库未接入时的降级方案 */
    private List<KnowledgeChunk> topMatches(List<KnowledgeChunk> chunks, String question) {
        List<String> terms = tokenize(question);
        Map<Long, Integer> scores = new HashMap<>();
        for (KnowledgeChunk c : chunks) {
            String lower = c.getContent().toLowerCase();
            int score = 0;
            for (String term : terms) {
                if (term.length() < 2) {
                    continue;
                }
                int idx = 0;
                while ((idx = lower.indexOf(term, idx)) >= 0) {
                    score++;
                    idx += term.length();
                }
            }
            scores.put(c.getId(), score);
        }
        return chunks.stream()
                .sorted(Comparator.comparingInt((KnowledgeChunk c) -> scores.getOrDefault(c.getId(), 0)).reversed())
                .limit(TOP_K)
                .toList();
    }

    private List<String> tokenize(String question) {
        String cleaned = question.toLowerCase().replaceAll("[^\\u4e00-\\u9fa5a-z0-9]+", " ");
        List<String> terms = new ArrayList<>(Arrays.asList(cleaned.split(" ")));
        // 中文整问句本身也算一个检索词
        String whole = cleaned.replaceAll(" ", "");
        if (whole.length() >= 4) {
            terms.add(whole);
        }
        terms.removeIf(String::isBlank);
        return terms;
    }

    // ---------- 内部 ----------

    private KnowledgeFile owned(Long fileId) {
        KnowledgeFile file = fileMapper.selectById(fileId);
        if (file == null || !file.getUserId().equals(UserContext.get())) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "知识文件不存在");
        }
        return file;
    }

    private String normalize(String s) {
        return s.replaceAll("[\\r\\n\\t]+", " ").replaceAll(" {2,}", " ").trim();
    }

    private String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
