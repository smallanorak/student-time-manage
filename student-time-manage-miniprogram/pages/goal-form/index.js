const api = require('../../utils/api');

Page({
  data: {
    editingId: null,
    studentId: null,
    form: {
      goalName: '',
      goalType: 0,
      targetValue: '',
      windowType: 0,
      rewardType: 0,
      rewardPoints: '',
      rewardGoodsId: ''
    },
    goalTypeOptions: ['连续打卡天数', '完成率', '无超时次数'],
    goalTypeIndex: 0,
    windowOptions: ['滚动周期', '自然周', '自定义'],
    windowIndex: 0,
    rewardOptions: ['积分奖励', '商品奖励'],
    rewardIndex: 0
  },

  onLoad(options) {
    const id = options && options.id ? Number(options.id) : null;
    const sid = api.getSelectedStudent() || (api.getMember() || {}).userId;
    this.setData({ editingId: id, studentId: sid });
    if (!id) return;
    if (!sid) return;
    api.goals(sid).then((d) => {
      const item = ((d && d.goals) || []).find((g) => g.id === id);
      if (!item) return;
      this.setData({
        goalTypeIndex: item.goalType || 0,
        windowIndex: item.windowType || 0,
        rewardIndex: item.rewardType || 0,
        form: {
          goalName: item.goalName,
          goalType: item.goalType || 0,
          targetValue: item.targetValue == null ? '' : String(item.targetValue),
          windowType: item.windowType || 0,
          rewardType: item.rewardType || 0,
          rewardPoints: item.rewardPoints == null ? '' : String(item.rewardPoints),
          rewardGoodsId: item.rewardGoodsId == null ? '' : String(item.rewardGoodsId)
        }
      });
    }).catch(() => {});
  },

  onInput(e) {
    const field = e.currentTarget.dataset.field;
    this.setData({ [`form.${field}`]: e.detail.value });
  },

  onGoalType(e) {
    const idx = Number(e.detail.value);
    this.setData({ goalTypeIndex: idx, 'form.goalType': idx });
  },

  onWindow(e) {
    const idx = Number(e.detail.value);
    this.setData({ windowIndex: idx, 'form.windowType': idx });
  },

  onReward(e) {
    const idx = Number(e.detail.value);
    this.setData({ rewardIndex: idx, 'form.rewardType': idx });
  },

  submit() {
    const f = this.data.form;
    if (!this.data.studentId) {
      wx.showToast({ title: '缺少孩子对象', icon: 'none' });
      return;
    }
    if (!f.goalName || !f.targetValue) {
      wx.showToast({ title: '请填写目标名称和目标值', icon: 'none' });
      return;
    }
    const body = {
      studentId: this.data.studentId,
      goalName: f.goalName,
      goalType: f.goalType,
      targetValue: Number(f.targetValue),
      windowType: f.windowType,
      rewardType: f.rewardType,
      rewardPoints: f.rewardType === 0 ? Number(f.rewardPoints || 0) : null,
      rewardGoodsId: f.rewardType === 1 ? Number(f.rewardGoodsId || 0) : null
    };
    const req = this.data.editingId
      ? api.updateGoal(this.data.editingId, body)
      : api.createGoal(body);
    req.then(() => {
      wx.showToast({ title: '已保存', icon: 'success' });
      wx.navigateBack();
    }).catch((e) => wx.showToast({ title: (e && e.message) || '保存失败', icon: 'none' }));
  }
});
