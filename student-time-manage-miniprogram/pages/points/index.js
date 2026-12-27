const api = require('../../utils/api');

Page({
  data: {
    account: null,
    details: []
  },

  onShow() {
    if (!api.getToken()) return;
  }
});
