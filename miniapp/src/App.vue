<script>
export default {
  onLaunch() {
    console.log('不鸽计划小程序启动')
  },
}
</script>

<style>
page {
  background-color: #f4f5fb;
  font-size: 28rpx;
  color: #1e293b;
}
.card {
  background: #ffffff;
  border-radius: 24rpx;
  padding: 28rpx;
  margin: 20rpx 24rpx;
  box-shadow: 0 6rpx 24rpx -8rpx rgba(30, 27, 75, 0.08);
}
.card-title {
  font-size: 30rpx;
  font-weight: 700;
  color: #26224e;
  margin-bottom: 18rpx;
}
.empty {
  color: #94a3b8;
  font-size: 26rpx;
  text-align: center;
  padding: 44rpx 0;
}
.btn-primary {
  background: linear-gradient(135deg, #6366e8, #5b5bd6);
  color: #ffffff;
  border-radius: 16rpx;
  font-size: 30rpx;
  font-weight: 600;
  box-shadow: 0 8rpx 20rpx -8rpx rgba(91, 91, 214, 0.55);
}
.btn-primary::after {
  border: none;
}
.tag {
  display: inline-block;
  font-size: 20rpx;
  padding: 4rpx 16rpx;
  border-radius: 999rpx;
  margin-right: 8rpx;
  font-weight: 500;
}
.tag-low {
  background: #e8f7ee;
  color: #16a34a;
}
.tag-mid {
  background: #fef3e2;
  color: #d97706;
}
.tag-high {
  background: #fdeaea;
  color: #dc2626;
}
.tag-info {
  background: #f0effc;
  color: #5b5bd6;
}
</style>
