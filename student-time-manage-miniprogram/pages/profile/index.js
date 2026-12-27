const api = require('../../utils/api');
const fmt = require('../../utils/format');

Page({
  data: {
    loggedIn: false,
    hasFamily: false,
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
    const hasFamily = !!member;
    this.setData({
      loggedIn: true,
      hasFamily,
      nickname: user ? user.nickname : '',
      roleText: fmt.roleText(member ? member.role : null),
      isParent: api.isParent(),
      isPrimary: api.isPrimaryParent(),
      selectedStudentId: api.getSelectedStudent()
    });
    if (hasFamily && api.isParent()) this.loadMembers();
  },

  loadMembers() {
    api.familyMembers().then((data) => {
      const members = this.decorateMembers((data && data.members) || []);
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

  decorateMembers(list) {
    return list.map((m) => ({
      ...m,
      roleText: fmt.roleText(m.role),
      statusText: fmt.memberStatusText(m.status)
    }));
  },

  onLogin() {
    api.loginWechat().then(() => { this.setData({ loggedIn: true }); this.onShow(); })
      .catch((e) => wx.showToast({ title: (e && e.message) || '登录失败', icon: 'none' }));
  },

  // 创建家庭：当前用户成为主家长，随后拉取本人成员关系回填会话。
  onCreateFamily() {
    wx.showModal({
      title: '创建家庭',
      editable: true,
      placeholderText: '家庭名称（可选，默认“我的家庭”）',
      success: (res) => {
        if (!res.confirm) return;
        const name = (res.content || '').trim();
        api.createFamily(name).then(() => this.refreshSelfMember())
          .catch((e) => wx.showToast({ title: (e && e.message) || '创建失败', icon: 'none' }));
      }
    });
  },

  refreshSelfMember() {
    api.familyMembers().then((data) => {
      const user = api.getUser();
      const members = (data && data.members) || [];
      const me = user ? members.find((m) => m.userId === user.id) : null;
      if (me) api.saveMembership(me);
      this.onShow();
    }).catch(() => this.onShow());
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

  onJoinRole(e) {
    this.setData({ joinRole: Number(e.currentTarget.dataset.role) });
  },

  submitJoin() {
    const code = this.data.joinCodeInput.trim();
    if (!code) {
      wx.showToast({ title: '请输入加入码', icon: 'none' });
      return;
    }
    api.joinFamily(code, this.data.joinRole).then(() => {
      wx.showToast({ title: '已提交加入', icon: 'success' });
      this.setData({ showJoin: false });
      this.refreshSelfMember();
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
