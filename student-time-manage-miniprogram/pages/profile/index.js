const api = require('../../utils/api');
const fmt = require('../../utils/format');

Page({
  data: {
    loggedIn: false,
    nickname: '',
    roleText: '',
    isParent: false,
    isPrimary: false,
    members: [],
    joinCode: '',
    selectedStudentId: null,
    showJoin: false,
    joinCodeInput: '',
    joinRole: 1
  },

  onShow() {
    if (!api.getToken()) {
      this.setData({ loggedIn: false });
      return;
    }
    const user = api.getUser();
    const member = api.getMember();
    this.setData({
      loggedIn: true,
      nickname: user ? user.nickname : '',
      roleText: fmt.roleText(member ? member.role : null),
      isParent: api.isParent(),
      isPrimary: api.isPrimaryParent(),
      selectedStudentId: api.getSelectedStudent()
    });
    if (api.isParent()) this.loadMembers();
  },

  loadMembers() {
    api.familyMembers().then((data) => {
      const members = (data && data.members) || [];
      this.setData({ members });
      if (!this.data.selectedStudentId) {
        const first = members.find((k) => k.role === 2);
        if (first) {
          api.setSelectedStudent(first.userId);
          this.setData({ selectedStudentId: first.userId });
        }
      }
    }).catch(() => {});
  },

  onLogin() {
    api.loginWechat().then(() => { this.setData({ loggedIn: true }); this.onShow(); })
      .catch((e) => wx.showToast({ title: (e && e.message) || '登录失败', icon: 'none' }));
  },

  onPickChild(e) {
    const id = e.currentTarget.dataset.id;
    api.setSelectedStudent(id);
    this.setData({ selectedStudentId: id });
    wx.showToast({ title: '已切换孩子', icon: 'success' });
  },

  onConfirm(e) {
    const userId = e.currentTarget.dataset.userid;
    api.confirmMember(userId).then(() => { wx.showToast({ title: '已确认', icon: 'success' }); this.loadMembers(); })
      .catch((err) => wx.showToast({ title: (err && err.message) || '操作失败', icon: 'none' }));
  },

  onRemove(e) {
    const userId = e.currentTarget.dataset.userid;
    wx.showModal({
      title: '移除成员',
      content: '确认将该成员移出家庭？',
      success: (res) => {
        if (!res.confirm) return;
        api.removeMember(userId).then(() => { this.loadMembers(); })
          .catch((err) => wx.showToast({ title: (err && err.message) || '操作失败', icon: 'none' }));
      }
    });
  },

  onShowJoinCode() {
    api.joinCode().then((d) => this.setData({ joinCode: (d && d.joinCode) || '' }))
      .catch((e) => wx.showToast({ title: (e && e.message) || '获取失败', icon: 'none' }));
  },

  openJoin() {
    this.setData({ showJoin: true, joinCodeInput: '', joinRole: 1 });
  },

  closeJoin() {
    this.setData({ showJoin: false });
  },

  onJoinCodeInput(e) {
    this.setData({ joinCodeInput: e.detail.value });
  },

  submitJoin() {
    const code = this.data.joinCodeInput.trim();
    if (!code) {
      wx.showToast({ title: '请输入加入码', icon: 'none' });
      return;
    }
    api.joinFamily(code, this.data.joinRole).then(() => {
      wx.showToast({ title: '已加入家庭', icon: 'success' });
      this.setData({ showJoin: false });
      this.onShow();
    }).catch((e) => wx.showToast({ title: (e && e.message) || '加入失败', icon: 'none' }));
  },

  onLogout() {
    wx.showModal({
      title: '退出登录',
      content: '确认退出当前账号？',
      success: (res) => {
        if (res.confirm) {
          api.clearSession();
          wx.reLaunch({ url: '/pages/home/index' });
        }
      }
    });
  }
});
