// 网络层：wx.request 封装、会话 token/member 存取、后端接口映射。
// BASE 为后端服务地址；生产域名在小程序后台「开发设置-服务器域名」配置，
// 仓库内不写真实服务器 IP。

const BASE = 'https://www.nohub.site/smtm/api/v1';

const TOKEN_KEY = 'smtm_token';
const USER_KEY = 'smtm_user';
const MEMBER_KEY = 'smtm_member';
const STUDENT_KEY = 'smtm_studentId';

function getToken() {
  return wx.getStorageSync(TOKEN_KEY) || '';
}

function getUser() {
  return wx.getStorageSync(USER_KEY) || null;
}

function getMember() {
  return wx.getStorageSync(MEMBER_KEY) || null;
}

function saveSession(token, user, member) {
  wx.setStorageSync(TOKEN_KEY, token || '');
  if (user) wx.setStorageSync(USER_KEY, user);
  if (member) wx.setStorageSync(MEMBER_KEY, member);
}

function saveMembership(member) {
  if (member) wx.setStorageSync(MEMBER_KEY, member);
}

function getSelectedStudent() {
  return wx.getStorageSync(STUDENT_KEY) || null;
}

function setSelectedStudent(studentId) {
  wx.setStorageSync(STUDENT_KEY, studentId || null);
}

function clearSession() {
  wx.removeStorageSync(TOKEN_KEY);
  wx.removeStorageSync(USER_KEY);
  wx.removeStorageSync(MEMBER_KEY);
  wx.removeStorageSync(STUDENT_KEY);
}

function role() {
  const m = getMember();
  return m ? m.role : null;
}

function isParent() {
  const r = role();
  return r === 0 || r === 1;
}

function isPrimaryParent() {
  return role() === 0;
}

function isChild() {
  return role() === 2;
}

function request(method, path, data) {
  return new Promise((resolve, reject) => {
    const header = { 'Content-Type': 'application/json' };
    const token = getToken();
    if (token) header.Authorization = 'Bearer ' + token;

    wx.request({
      url: BASE + path,
      method: method,
      data: data || {},
      header: header,
      success(res) {
        const body = res.data || {};
        if (body.code === 0) {
          resolve(body.data);
        } else {
          reject({ code: body.code, message: body.message || '请求失败' });
        }
      },
      fail(err) {
        reject({ code: -1, message: (err && err.errMsg) || '网络异常' });
      }
    });
  });
}

// 微信免密登录：wx.login 取 code，后端 code2session 归并用户并签发 token。
function loginWechat(nickname, avatarUrl) {
  return new Promise((resolve, reject) => {
    wx.login({
      success: (loginRes) => {
        request('POST', '/auth/login/wechat', {
          code: loginRes.code,
          nickname: nickname,
          avatarUrl: avatarUrl
        }).then((data) => {
          saveSession(data && data.token, data && data.user, data && data.member);
          resolve(data);
        }).catch(reject);
      },
      fail(err) {
        reject({ code: -1, message: (err && err.errMsg) || '登录失败' });
      }
    });
  });
}

// ---------- 家庭 ----------

function familyMembers() {
  return request('GET', '/families/members');
}

function createFamily(name) {
  return request('POST', '/families', { name: name });
}

function joinCode() {
  return request('POST', '/families/join-code');
}

function joinFamily(joinCode, role) {
  return request('POST', '/families/join', { joinCode: joinCode, role: role });
}

function confirmMember(userId) {
  return request('POST', '/families/members/' + userId + '/confirm');
}

function removeMember(userId) {
  return request('DELETE', '/families/members/' + userId);
}

// ---------- 模板 ----------

function templates(studentId) {
  const q = studentId ? '?studentId=' + studentId : '';
  return request('GET', '/templates' + q);
}

function createTemplate(body) {
  return request('POST', '/templates', body);
}

function updateTemplate(id, body) {
  return request('PUT', '/templates/' + id, body);
}

function disableTemplate(id) {
  return request('POST', '/templates/' + id + '/disable');
}

function enableTemplate(id) {
  return request('POST', '/templates/' + id + '/enable');
}

function generateInstances(id, days) {
  return request('POST', '/templates/' + id + '/generate?days=' + (days || 7));
}

// ---------- 任务 ----------

function todayTasks(studentId) {
  return request('GET', '/tasks/today?studentId=' + studentId);
}

function calendarTasks(studentId, from, to) {
  return request('GET', '/tasks/calendar?studentId=' + studentId + '&from=' + from + '&to=' + to);
}

function checkIn(id, remark, attachments) {
  const body = {};
  if (remark) body.remark = remark;
  if (attachments) body.attachments = attachments;
  return request('POST', '/tasks/' + id + '/check-in', body);
}

function reviewTask(id, pass, note) {
  return request('POST', '/tasks/' + id + '/review', { pass: pass, note: note });
}

function leaveTask(id, reason) {
  return request('POST', '/tasks/' + id + '/leave', { reason: reason });
}

function skipTask(id) {
  return request('POST', '/tasks/' + id + '/skip');
}

// ---------- 积分 ----------

function pointsAccount(studentId) {
  return request('GET', '/points/account?studentId=' + studentId);
}

function pointsDetails(studentId, page, size) {
  return request('GET', '/points/details?studentId=' + studentId + '&page=' + (page || 1) + '&size=' + (size || 20));
}

function adjustPoints(studentId, changePoints, remark) {
  return request('POST', '/points/adjust', { studentId: studentId, changePoints: changePoints, remark: remark });
}

// ---------- 商品 ----------

function goods() {
  return request('GET', '/goods');
}

function createGoods(body) {
  return request('POST', '/goods', body);
}

function updateGoods(id, body) {
  return request('PUT', '/goods/' + id, body);
}

function offShelfGoods(id) {
  return request('POST', '/goods/' + id + '/off-shelf');
}

function onShelfGoods(id) {
  return request('POST', '/goods/' + id + '/on-shelf');
}

function exchangeGoods(id) {
  return request('POST', '/goods/' + id + '/exchange');
}

// ---------- 兑换记录 ----------

function exchanges(studentId) {
  return request('GET', '/exchanges?studentId=' + studentId);
}

function deliverExchange(id, note) {
  return request('POST', '/exchanges/' + id + '/deliver', { note: note });
}

function cancelExchange(id, reason) {
  return request('POST', '/exchanges/' + id + '/cancel', { reason: reason });
}

// ---------- 目标 ----------

function goals(studentId) {
  return request('GET', '/goals?studentId=' + studentId);
}

function createGoal(body) {
  return request('POST', '/goals', body);
}

function updateGoal(id, body) {
  return request('PUT', '/goals/' + id, body);
}

function fulfillGoal(id) {
  return request('POST', '/goals/' + id + '/fulfill');
}

function cancelGoal(id) {
  return request('POST', '/goals/' + id + '/cancel');
}

// ---------- 概览 ----------

function overview(studentId) {
  return request('GET', '/stat/overview?studentId=' + studentId);
}

module.exports = {
  BASE,
  getToken,
  getUser,
  getMember,
  saveSession,
  saveMembership,
  getSelectedStudent,
  setSelectedStudent,
  clearSession,
  role,
  isParent,
  isPrimaryParent,
  isChild,
  loginWechat,
  familyMembers,
  createFamily,
  joinCode,
  joinFamily,
  confirmMember,
  removeMember,
  templates,
  createTemplate,
  updateTemplate,
  disableTemplate,
  enableTemplate,
  generateInstances,
  todayTasks,
  calendarTasks,
  checkIn,
  reviewTask,
  leaveTask,
  skipTask,
  pointsAccount,
  pointsDetails,
  adjustPoints,
  goods,
  createGoods,
  updateGoods,
  offShelfGoods,
  onShelfGoods,
  exchangeGoods,
  exchanges,
  deliverExchange,
  cancelExchange,
  goals,
  createGoal,
  updateGoal,
  fulfillGoal,
  cancelGoal,
  overview
};
