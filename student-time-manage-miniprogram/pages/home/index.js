const api = require('../../utils/api');
const fmt = require('../../utils/format');

Page({
  data: {
    loggedIn: false,
    isParent: false,
    isChild: false,
    studentId: null,
    overview: null,
    tasks: [],
    loading: false,
    error: ''
  },

  onShow() {
    if (!api.getToken()) {
      this.setData({ loggedIn: false });
      return;
    }
    this.setData({ loggedIn: true, isParent: api.isParent(), isChild: api.isChild() });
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
        const kids = (data && data.members) || [];
        const first = kids.find((k) => k.role === 2);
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
      this.setData({ error: '暂无可查看的孩子，请先在「我的」完善家庭关系' });
      return;
    }
    this.setData({ loading: true, error: '' });
    const tasksP = api.todayTasks(sid)
      .then((d) => this.setData({ tasks: this.decorate((d && d.tasks) || []) }));
    const ovP = api.overview(sid).then((d) => this.setData({ overview: d })).catch(() => {});
    Promise.all([tasksP, ovP])
      .then(() => this.setData({ loading: false }))
      .catch((e) => this.setData({ loading: false, error: (e && e.message) || '加载失败' }));
  },

  decorate(list) {
    return list.map((t) => ({
      ...t,
      statusText: fmt.taskStatusText(t.status)
    }));
  },

  goTemplate() {
    wx.navigateTo({ url: '/pages/template/index' });
  },

  onLogin() {
    api.loginWechat().then(() => {
      this.setData({ loggedIn: true });
      this.onShow();
    }).catch((e) => wx.showToast({ title: (e && e.message) || '登录失败', icon: 'none' }));
  },

  onCheckIn(e) {
    const id = e.currentTarget.dataset.id;
    api.checkIn(id).then(() => {
      wx.showToast({ title: '已提交打卡', icon: 'success' });
      this.refresh();
    }).catch((e) => wx.showToast({ title: (e && e.message) || '操作失败', icon: 'none' }));
  },

  onLeave(e) {
    const id = e.currentTarget.dataset.id;
    wx.showModal({
      title: '请假',
      editable: true,
      placeholderText: '请假原因（可选）',
      success: (res) => {
        if (!res.confirm) return;
        api.leaveTask(id, res.content || '').then(() => {
          wx.showToast({ title: '已提交请假', icon: 'success' });
          this.refresh();
        }).catch((err) => wx.showToast({ title: (err && err.message) || '操作失败', icon: 'none' }));
      }
    });
  },

  onSkip(e) {
    const id = e.currentTarget.dataset.id;
    wx.showModal({
      title: '跳过任务',
      content: '确认跳过本次任务？',
      success: (res) => {
        if (!res.confirm) return;
        api.skipTask(id).then(() => {
          wx.showToast({ title: '已跳过', icon: 'success' });
          this.refresh();
        }).catch((err) => wx.showToast({ title: (err && err.message) || '操作失败', icon: 'none' }));
      }
    });
  },

  onReview(e) {
    const { id, pass } = e.currentTarget.dataset;
    wx.showModal({
      title: pass ? '通过' : '驳回',
      editable: true,
      placeholderText: '审核备注（可选）',
      success: (res) => {
        if (!res.confirm) return;
        api.reviewTask(id, pass, res.content || '').then(() => {
          wx.showToast({ title: '已审核', icon: 'success' });
          this.refresh();
        }).catch((err) => wx.showToast({ title: (err && err.message) || '操作失败', icon: 'none' }));
      }
    });
  }
});
