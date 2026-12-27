const api = require('../../utils/api');

Page({
  data: {
    loggedIn: false,
    nickname: ''
  },

  onShow() {
    const user = api.getUser();
    this.setData({
      loggedIn: !!api.getToken(),
      nickname: user && user.nickname ? user.nickname : ''
    });
  },

  onLogout() {
    wx.showModal({
      title: '退出登录',
      content: '确认退出当前账号？',
      success(res) {
        if (res.confirm) {
          api.clearSession();
          wx.reLaunch({ url: '/pages/home/index' });
        }
      }
    });
  }
});
