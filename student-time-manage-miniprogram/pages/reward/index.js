const api = require('../../utils/api');

Page({
  data: {
    goods: [],
    goals: []
  },

  onShow() {
    if (!api.getToken()) return;
  }
});
