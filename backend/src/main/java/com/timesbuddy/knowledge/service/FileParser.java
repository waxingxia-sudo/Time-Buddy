package com.timesbuddy.knowledge.service;

import com.timesbuddy.common.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;

/**
 * 课程资料文本提取：PDF 用 PDFBox，DOCX/PPTX 用 POI。
 */
@Slf4j
@Component
public class FileParser {

    static {
        // 课件内嵌大量图片/媒体时 zip 条目会超过 POI 默认的 1000，被误判为 zip 炸弹
        org.apache.poi.openxml4j.util.ZipSecureFile.setMaxFileCount(20_000);
    }

    public String extract(Path file, String type) {
        try {
            String text = switch (type) {
                case "PDF" -> extractPdf(file);
                case "DOCX" -> extractDocx(file);
                case "PPTX" -> extractPptx(file);
                default -> throw new BusinessException("不支持的文件类型：" + type);
            };
            return clean(text);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.warn("文件解析失败 {}: {}", file, e.getMessage());
            throw new BusinessException("文件文本提取失败，可能是损坏或加密文件");
        }
    }

    /**
     * 清洗提取文本：PDF 数学公式多用嵌入字体且缺少 ToUnicode 映射，
     * 提取出来是私用区/替换符等乱码，直接剔除，避免污染片段与 AI 摘要。
     */
    private String clean(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            boolean pua = c >= 0xE000 && c <= 0xF8FF;
            boolean ctrl = (c < 0x20 && c != '\n' && c != '\t') || (c >= 0x7F && c < 0xA0);
            if (pua || ctrl || c == '\uFFFD') {
                continue;
            }
            sb.append(c);
        }
        return sb.toString().replaceAll("\\n{3,}", "\n\n").trim();
    }

    private String extractPdf(Path file) throws Exception {
        try (PDDocument doc = PDDocument.load(file.toFile())) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            return stripper.getText(doc);
        }
    }

    private String extractDocx(Path file) throws Exception {
        try (InputStream in = java.nio.file.Files.newInputStream(file);
             XWPFDocument doc = new XWPFDocument(in)) {
            StringBuilder sb = new StringBuilder();
            for (XWPFParagraph p : doc.getParagraphs()) {
                String text = p.getText();
                if (text != null && !text.isBlank()) {
                    sb.append(text.trim()).append('\n');
                }
            }
            for (XWPFTable table : doc.getTables()) {
                for (XWPFTableRow row : table.getRows()) {
                    List<XWPFTableCell> cells = row.getTableCells();
                    for (int i = 0; i < cells.size(); i++) {
                        sb.append(cells.get(i).getText().trim());
                        sb.append(i == cells.size() - 1 ? '\n' : '\t');
                    }
                }
            }
            return sb.toString();
        }
    }

    private String extractPptx(Path file) throws Exception {
        try (InputStream in = java.nio.file.Files.newInputStream(file);
             XMLSlideShow ppt = new XMLSlideShow(in)) {
            StringBuilder sb = new StringBuilder();
            int no = 1;
            for (var slide : ppt.getSlides()) {
                sb.append("--- 第 ").append(no++).append(" 页 ---\n");
                for (var shape : slide.getShapes()) {
                    if (shape instanceof org.apache.poi.xslf.usermodel.XSLFTextShape textShape) {
                        String text = textShape.getText();
                        if (text != null && !text.isBlank()) {
                            sb.append(text.trim()).append('\n');
                        }
                    }
                }
            }
            return sb.toString();
        }
    }
}
