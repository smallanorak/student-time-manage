const api = require('../../utils/api');
const fmt = require('../../utils/format');

Page({
  data: {
    loggedIn: false,
    isParent: false,
    studentId: null,
    account: null,
    details: [],
    loading: false,
    error: '',
    showAdjust: false,
    adjustPoints: '',
    adjustRemark: ''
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
    const accP = api.pointsAccount(sid).then((d) => this.setData({ account: d }));
    const detP = api.pointsDetails(sid, 1, 50).then((d) =>
      this.setData({ details: this.decorate((d && d.list) || []) }));
    Promise.all([accP, detP])
      .then(() => this.setData({ loading: false }))
      .catch((e) => this.setData({ loading: false, error: (e && e.message) || '加载失败' }));
  },

  decorate(list) {
    return list.map((d) => ({ ...d, typeText: fmt.pointsChangeTypeText(d.changeType) }));
  },

  onLogin() {
    api.loginWechat().then(() => { this.setData({ loggedIn: true }); this.onShow(); })
      .catch((e) => wx.showToast({ title: (e && e.message) || '登录失败', icon: 'none' }));
  },

  openAdjust() {
    this.setData({ showAdjust: true, adjustPoints: '', adjustRemark: '' });
  },

  closeAdjust() {
    this.setData({ showAdjust: false });
  },

  onAdjustInput(e) {
    this.setData({ adjustPoints: e.detail.value });
  },

  onRemarkInput(e) {
    this.setData({ adjustRemark: e.detail.value });
  },

  submitAdjust() {
    const sid = this.data.studentId;
    const change = parseInt(this.data.adjustPoints, 10);
    if (!sid || isNaN(change)) {
      wx.showToast({ title: '请输入有效分数', icon: 'none' });
      return;
    }
    api.adjustPoints(sid, change, this.data.adjustRemark || '家长调整')
      .then(() => {
        wx.showToast({ title: '已调整', icon: 'success' });
        this.setData({ showAdjust: false });
        this.refresh();
      })
      .catch((e) => wx.showToast({ title: (e && e.message) || '操作失败', icon: 'none' }));
  }
});
