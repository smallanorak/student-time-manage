const api = require('../../utils/api');
const fmt = require('../../utils/format');

Page({
  data: {
    loggedIn: false,
    isParent: false,
    studentId: null,
    goods: [],
    goals: [],
    exchanges: [],
    loading: false,
    error: ''
  },

  onShow() {
    if (!api.getToken()) {
      this.setData({ loggedIn: false });
      return;
    }
    this.setData({ loggedIn: true, isParent: api.isParent() });
    this.resolveStudent().then(() => this.refresh());
  },

  resolveStudent() {
    return new Promise((resolve) => {
      if (api.isChild()) {
        const m = api.getMember();
        this.setData({ studentId: m ? m.userId : null });
        return resolve();
      }
      const sid = api.getSelectedStudent();
      if (sid) {
        this.setData({ studentId: sid });
        return resolve();
      }
      api.familyMembers().then((data) => {
        const first = ((data && data.members) || []).find((k) => k.role === 2);
        if (first) {
          api.setSelectedStudent(first.userId);
          this.setData({ studentId: first.userId });
        }
        resolve();
      }).catch(() => resolve());
    });
  },

  refresh() {
    const sid = this.data.studentId;
    if (!sid) {
      this.setData({ error: '暂无可查看的孩子' });
      return;
    }
    this.setData({ loading: true, error: '' });
    api.goods().then((d) => {
      const goods = this.decorateGoods((d && d.goods) || []);
      this.setData({ goods });
      return Promise.all([
        api.goals(sid).then((g) => this.setData({ goals: this.decorateGoals((g && g.goals) || []) })),
        api.exchanges(sid).then((x) =>
          this.setData({ exchanges: this.decorateEx((x && x.records) || [], goods) }))
      ]);
    })
      .then(() => this.setData({ loading: false }))
      .catch((e) => this.setData({ loading: false, error: (e && e.message) || '加载失败' }));
  },

  decorateGoods(list) {
    return list.map((g) => {
      const soldOut = g.stockType === 1 && (g.stockRemaining == null || g.stockRemaining <= 0);
      return { ...g, soldOut };
    });
  },

  decorateGoals(list) {
    return list.map((g) => ({ ...g, statusText: fmt.goalStatusText(g.status) }));
  },

  decorateEx(list, goods) {
    return list.map((e) => ({
      ...e,
      statusText: fmt.exchangeStatusText(e.status),
      goodsName: (goods.find((x) => x.id === e.goodsId) || {}).name || '商品#' + e.goodsId
    }));
  },

  goodsName(id) {
    const g = this.data.goods.find((x) => x.id === id);
    return g ? g.name : '商品#' + id;
  },

  onLogin() {
    api.loginWechat().then(() => { this.setData({ loggedIn: true }); this.onShow(); })
      .catch((e) => wx.showToast({ title: (e && e.message) || '登录失败', icon: 'none' }));
  },

  onExchange(e) {
    const id = e.currentTarget.dataset.id;
    api.exchangeGoods(id).then(() => {
      wx.showToast({ title: '兑换成功', icon: 'success' });
      this.refresh();
    }).catch((e) => wx.showToast({ title: (e && e.message) || '兑换失败', icon: 'none' }));
  },

  onToggleShelf(e) {
    const { id, status } = e.currentTarget.dataset;
    const action = status === 1 ? api.onShelfGoods(id) : api.offShelfGoods(id);
    action.then(() => { this.refresh(); })
      .catch((err) => wx.showToast({ title: (err && err.message) || '操作失败', icon: 'none' }));
  },

  onFulfillGoal(e) {
    const id = e.currentTarget.dataset.id;
    api.fulfillGoal(id).then(() => { wx.showToast({ title: '已兑现', icon: 'success' }); this.refresh(); })
      .catch((err) => wx.showToast({ title: (err && err.message) || '操作失败', icon: 'none' }));
  },

  onCancelGoal(e) {
    const id = e.currentTarget.dataset.id;
    wx.showModal({
      title: '取消目标',
      content: '确认取消该目标？',
      success: (res) => {
        if (!res.confirm) return;
        api.cancelGoal(id).then(() => { this.refresh(); })
          .catch((err) => wx.showToast({ title: (err && err.message) || '操作失败', icon: 'none' }));
      }
    });
  },

  onDeliver(e) {
    const id = e.currentTarget.dataset.id;
    api.deliverExchange(id).then(() => { wx.showToast({ title: '已发放', icon: 'success' }); this.refresh(); })
      .catch((err) => wx.showToast({ title: (err && err.message) || '操作失败', icon: 'none' }));
  },

  onCancelExchange(e) {
    const id = e.currentTarget.dataset.id;
    wx.showModal({
      title: '取消兑换',
      editable: true,
      placeholderText: '取消原因（可选）',
      success: (res) => {
        if (!res.confirm) return;
        api.cancelExchange(id, res.content || '').then(() => { this.refresh(); })
          .catch((err) => wx.showToast({ title: (err && err.message) || '操作失败', icon: 'none' }));
      }
    });
  },

  addGoods() {
    wx.navigateTo({ url: '/pages/goods-form/index' });
  },

  addGoal() {
    wx.navigateTo({ url: '/pages/goal-form/index' });
  },

  editGoods(e) {
    wx.navigateTo({ url: '/pages/goods-form/index?id=' + e.currentTarget.dataset.id });
  },

  editGoal(e) {
    wx.navigateTo({ url: '/pages/goal-form/index?id=' + e.currentTarget.dataset.id });
  }
});
