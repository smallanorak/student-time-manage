const api = require('../../utils/api');

Page({
  data: {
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
    windowOptions: ['滚动', '自然周', '自定义'],
    rewardOptions: ['积分奖励', '商品奖励'],
    goalTypeIndex: 0,
    windowIndex: 0,
    rewardIndex: 0
  },

  onLoad() {
    const m = api.getMember();
    let sid = api.getSelectedStudent();
    if (!sid && api.isChild()) sid = m ? m.userId : null;
    this.setData({ studentId: sid });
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
    api.createGoal(body).then(() => {
      wx.showToast({ title: '已保存', icon: 'success' });
      wx.navigateBack();
    }).catch((e) => wx.showToast({ title: (e && e.message) || '保存失败', icon: 'none' }));
  }
});
