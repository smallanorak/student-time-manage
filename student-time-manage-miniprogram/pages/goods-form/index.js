const api = require('../../utils/api');

Page({
  data: {
    editingId: null,
    form: {
      name: '',
      goodsDesc: '',
      costPoints: '',
      stockType: 0,
      stockTotal: '',
      iconUrl: ''
    },
    stockOptions: ['不限量', '限量'],
    stockIndex: 0
  },

  onLoad(options) {
    const id = options && options.id ? Number(options.id) : null;
    if (!id) return;
    this.setData({ editingId: id });
    api.goods().then((d) => {
      const item = ((d && d.goods) || []).find((g) => g.id === id);
      if (!item) return;
      this.setData({
        stockIndex: item.stockType || 0,
        form: {
          name: item.name,
          goodsDesc: item.goodsDesc || '',
          costPoints: item.costPoints === 0 ? '' : String(item.costPoints),
          stockType: item.stockType || 0,
          stockTotal: item.stockTotal == null ? '' : String(item.stockTotal),
          iconUrl: item.iconUrl || ''
        }
      });
    }).catch(() => {});
  },

  onInput(e) {
    const field = e.currentTarget.dataset.field;
    this.setData({ [`form.${field}`]: e.detail.value });
  },

  onStockPick(e) {
    const idx = Number(e.detail.value);
    this.setData({ stockIndex: idx, 'form.stockType': idx });
  },

  submit() {
    const f = this.data.form;
    if (!f.name || !f.costPoints) {
      wx.showToast({ title: '请填写商品名称和兑换积分', icon: 'none' });
      return;
    }
    const body = {
      name: f.name,
      goodsDesc: f.goodsDesc,
      iconUrl: f.iconUrl,
      costPoints: Number(f.costPoints),
      stockType: f.stockType,
      stockTotal: f.stockType === 1 ? Number(f.stockTotal || 0) : null
    };
    const req = this.data.editingId
      ? api.updateGoods(this.data.editingId, body)
      : api.createGoods(body);
    req.then(() => {
      wx.showToast({ title: '已保存', icon: 'success' });
      wx.navigateBack();
    }).catch((e) => wx.showToast({ title: (e && e.message) || '保存失败', icon: 'none' }));
  }
});
