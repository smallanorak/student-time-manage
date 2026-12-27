const api = require('../../utils/api');

Page({
  data: {
    tasks: []
  },

  onShow() {
    this.refresh();
  },

  refresh() {
    // 待登录后按当前孩子加载今日任务；骨架阶段占位。
    if (!api.getToken()) return;
  }
});
