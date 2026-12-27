const api = require('../../utils/api');

Page({
  data: {
    studentId: null,
    templates: [],
    showForm: false,
    editing: null,
    form: {
      name: '',
      taskDesc: '',
      cycleType: 0,
      cycleValue: '',
      startTime: '',
      endTime: '',
      pointsRule: 0,
      pointsValue: '',
      overtimePoints: '',
      reminderInterval: 5
    },
    cycleOptions: ['单次', '每周指定天数', '固定日期'],
    ruleOptions: ['按时全额', '超时打折', '超时不计'],
    reminderOptions: ['5 分钟', '10 分钟', '15 分钟'],
    reminderValues: [5, 10, 15],
    cycleIndex: 0,
    ruleIndex: 0,
    reminderIndex: 0,
    cycleValuePlaceholder: '单次任务请填日期（如 2026-01-01）'
  },

  onShow() {
    const m = api.getMember();
    let sid = api.getSelectedStudent();
    if (!sid && api.isChild()) sid = m ? m.userId : null;
    this.setData({ studentId: sid });
    if (sid) this.load();
  },

  load() {
    api.templates(this.data.studentId).then((d) =>
      this.setData({ templates: (d && d.templates) || [] }))
      .catch((e) => wx.showToast({ title: (e && e.message) || '加载失败', icon: 'none' }));
  },

  onInput(e) {
    const field = e.currentTarget.dataset.field;
    this.setData({ [`form.${field}`]: e.detail.value });
  },

  onCycle(e) {
    const idx = Number(e.detail.value);
    this.setData({ cycleIndex: idx, 'form.cycleType': idx, cycleValuePlaceholder: this.cyclePlaceholder(idx) });
  },

  onRule(e) {
    const idx = Number(e.detail.value);
    this.setData({ ruleIndex: idx, 'form.pointsRule': idx });
  },

  onReminder(e) {
    const idx = Number(e.detail.value);
    this.setData({ reminderIndex: idx, 'form.reminderInterval': this.data.reminderValues[idx] });
  },

  cyclePlaceholder(idx) {
    if (idx === 1) return '每周命中星期，1-7 逗号分隔（如 1,3,5）';
    if (idx === 2) return '固定日期，逗号分隔（如 2026-01-01,2026-01-03）';
    return '单次任务请填日期（如 2026-01-01）';
  },

  toHM(value) {
    if (!value) return '';
    return value.length > 5 ? value.slice(0, 5) : value;
  },

  openCreate() {
    this.setData({
      editing: null,
      showForm: true,
      form: {
        name: '', taskDesc: '', cycleType: 0, cycleValue: '', startTime: '', endTime: '',
        pointsRule: 0, pointsValue: '', overtimePoints: '', reminderInterval: 5
      },
      cycleIndex: 0, ruleIndex: 0, reminderIndex: 0,
      cycleValuePlaceholder: this.cyclePlaceholder(0)
    });
  },

  openEdit(e) {
    const t = this.data.templates.find((x) => x.id === e.currentTarget.dataset.id);
    if (!t) return;
    const reminderIndex = this.data.reminderValues.indexOf(t.reminderInterval);
    this.setData({
      editing: t.id,
      showForm: true,
      form: {
        name: t.name, taskDesc: t.taskDesc, cycleType: t.cycleType, cycleValue: t.cycleValue,
        startTime: this.toHM(t.startTime), endTime: this.toHM(t.endTime),
        pointsRule: t.pointsRule, pointsValue: t.pointsValue, overtimePoints: t.overtimePoints,
        reminderInterval: t.reminderInterval
      },
      cycleIndex: t.cycleType, ruleIndex: t.pointsRule,
      reminderIndex: reminderIndex < 0 ? 0 : reminderIndex,
      cycleValuePlaceholder: this.cyclePlaceholder(t.cycleType)
    });
  },

  closeForm() {
    this.setData({ showForm: false });
  },

  submit() {
    const f = this.data.form;
    if (!this.data.studentId) {
      wx.showToast({ title: '缺少孩子对象', icon: 'none' });
      return;
    }
    if (!f.name || !f.pointsValue) {
      wx.showToast({ title: '请填写模板名称和积分值', icon: 'none' });
      return;
    }
    if (!f.startTime || !f.endTime) {
      wx.showToast({ title: '请设置任务起止时段', icon: 'none' });
      return;
    }
    if (!f.cycleValue) {
      wx.showToast({ title: this.data.cycleValuePlaceholder, icon: 'none' });
      return;
    }
    const body = {
      studentId: this.data.studentId,
      name: f.name,
      taskDesc: f.taskDesc,
      cycleType: f.cycleType,
      cycleValue: f.cycleValue,
      startTime: f.startTime.length === 5 ? f.startTime + ':00' : f.startTime,
      endTime: f.endTime.length === 5 ? f.endTime + ':00' : f.endTime,
      pointsRule: f.pointsRule,
      pointsValue: Number(f.pointsValue),
      overtimePoints: Number(f.overtimePoints || 0),
      reminderInterval: f.reminderInterval
    };
    const req = this.data.editing
      ? api.updateTemplate(this.data.editing, body)
      : api.createTemplate(body);
    req.then(() => {
      wx.showToast({ title: '已保存', icon: 'success' });
      this.setData({ showForm: false });
      this.load();
    }).catch((e) => wx.showToast({ title: (e && e.message) || '保存失败', icon: 'none' }));
  },

  onToggle(e) {
    const { id, status } = e.currentTarget.dataset;
    const req = status === 1 ? api.enableTemplate(id) : api.disableTemplate(id);
    req.then(() => this.load())
      .catch((err) => wx.showToast({ title: (err && err.message) || '操作失败', icon: 'none' }));
  },

  onGenerate(e) {
    const id = e.currentTarget.dataset.id;
    api.generateInstances(id, 7).then(() => {
      wx.showToast({ title: '已生成近期任务', icon: 'success' });
    }).catch((err) => wx.showToast({ title: (err && err.message) || '生成失败', icon: 'none' }));
  }
});
