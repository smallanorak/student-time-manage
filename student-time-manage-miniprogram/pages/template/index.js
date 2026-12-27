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
      reminderInterval: ''
    },
    cycleOptions: ['单次', '每周指定天数', '固定日期'],
    ruleOptions: ['按时全额', '超时打折', '超时不计'],
    cycleIndex: 0,
    ruleIndex: 0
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
    this.setData({ cycleIndex: idx, 'form.cycleType': idx });
  },

  onRule(e) {
    const idx = Number(e.detail.value);
    this.setData({ ruleIndex: idx, 'form.pointsRule': idx });
  },

  openCreate() {
    this.setData({
      editing: null,
      showForm: true,
      form: {
        name: '', taskDesc: '', cycleType: 0, cycleValue: '', startTime: '', endTime: '',
        pointsRule: 0, pointsValue: '', overtimePoints: '', reminderInterval: ''
      },
      cycleIndex: 0, ruleIndex: 0
    });
  },

  openEdit(e) {
    const t = this.data.templates.find((x) => x.id === e.currentTarget.dataset.id);
    if (!t) return;
    this.setData({
      editing: t.id,
      showForm: true,
      form: {
        name: t.name, taskDesc: t.taskDesc, cycleType: t.cycleType, cycleValue: t.cycleValue,
        startTime: (t.startTime || '').slice(0, 10), endTime: (t.endTime || '').slice(0, 10),
        pointsRule: t.pointsRule, pointsValue: t.pointsValue, overtimePoints: t.overtimePoints,
        reminderInterval: t.reminderInterval
      },
      cycleIndex: t.cycleType, ruleIndex: t.pointsRule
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
    const body = {
      studentId: this.data.studentId,
      name: f.name,
      taskDesc: f.taskDesc,
      cycleType: f.cycleType,
      cycleValue: f.cycleValue,
      startTime: f.startTime,
      endTime: f.endTime,
      pointsRule: f.pointsRule,
      pointsValue: Number(f.pointsValue),
      overtimePoints: Number(f.overtimePoints || 0),
      reminderInterval: Number(f.reminderInterval || 0)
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
