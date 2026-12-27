// 状态/枚举文案映射，与后端枚举常量保持一致。

const TASK_STATUS_TEXT = ['待开始', '待审核', '已完成', '已驳回', '未完成', '请假', '跳过', '已取消'];
const GOAL_STATUS_TEXT = ['未达成', '已达成待兑现', '已兑现', '已取消'];
const EXCHANGE_STATUS_TEXT = ['待发放', '已发放', '已取消'];
const POINTS_CHANGE_TYPE_TEXT = ['任务完成', '超时完成', '目标奖励', '商品兑换', '家长调整'];
const ROLE_TEXT = ['主家长', '共管家长', '孩子'];
const MEMBER_STATUS_TEXT = ['待确认', '正常', '已移除'];

function taskStatusText(s) {
  return TASK_STATUS_TEXT[s] || '未知';
}

function goalStatusText(s) {
  return GOAL_STATUS_TEXT[s] || '未知';
}

function exchangeStatusText(s) {
  return EXCHANGE_STATUS_TEXT[s] || '未知';
}

function pointsChangeTypeText(t) {
  return POINTS_CHANGE_TYPE_TEXT[t] || '其他';
}

function roleText(r) {
  return ROLE_TEXT[r] || '未知';
}

function memberStatusText(s) {
  return MEMBER_STATUS_TEXT[s] || '未知';
}

module.exports = {
  taskStatusText,
  goalStatusText,
  exchangeStatusText,
  pointsChangeTypeText,
  roleText,
  memberStatusText
};
