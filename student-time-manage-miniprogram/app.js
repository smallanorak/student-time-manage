const api = require('./utils/api');

App({
  globalData: {
    user: api.getUser()
  },

  onLaunch() {
    // 会话 token 由本地存储恢复；未登录时各页面按需引导 wx.login 登录。
    this.globalData.user = api.getUser();
  }
});
