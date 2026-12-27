// 网络层：wx.request 封装、会话 token 存取、后端接口映射。
// BASE 为后端服务地址；生产域名在小程序后台「开发设置-服务器域名」配置，
// 仓库内不写真实服务器 IP。

const BASE = 'https://example.com/api/v1';

const TOKEN_KEY = 'smtm_token';
const USER_KEY = 'smtm_user';

function getToken() {
  return wx.getStorageSync(TOKEN_KEY) || '';
}

function saveSession(token, user) {
  wx.setStorageSync(TOKEN_KEY, token || '');
  if (user) wx.setStorageSync(USER_KEY, user);
}

function getUser() {
  return wx.getStorageSync(USER_KEY) || null;
}

function clearSession() {
  wx.removeStorageSync(TOKEN_KEY);
  wx.removeStorageSync(USER_KEY);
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
          saveSession(data && data.token, data && data.user);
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

function joinFamily(joinCode, role) {
  return request('POST', '/families/join', { joinCode: joinCode, role: role });
}

// ---------- 任务 ----------

function todayTasks(studentId) {
  return request('GET', '/tasks/today?studentId=' + studentId);
}

function checkIn(id, remark) {
  return request('POST', '/tasks/' + id + '/check-in', { remark: remark });
}

function reviewTask(id, pass, note) {
  return request('POST', '/tasks/' + id + '/review', { pass: pass, note: note });
}

// ---------- 积分 ----------

function pointsAccount(studentId) {
  return request('GET', '/points/account?studentId=' + studentId);
}

function pointsDetails(studentId, page, size) {
  return request('GET', '/points/details?studentId=' + studentId + '&page=' + (page || 1) + '&size=' + (size || 20));
}

// ---------- 商品 / 兑换 ----------

function goods() {
  return request('GET', '/goods');
}

function exchangeGoods(id) {
  return request('POST', '/goods/' + id + '/exchange');
}

function exchanges(studentId) {
  return request('GET', '/exchanges?studentId=' + studentId);
}

// ---------- 目标 ----------

function goals(studentId) {
  return request('GET', '/goals?studentId=' + studentId);
}

// ---------- 概览 ----------

function overview(studentId) {
  return request('GET', '/stat/overview?studentId=' + studentId);
}

module.exports = {
  BASE,
  getToken,
  getUser,
  clearSession,
  loginWechat,
  familyMembers,
  createFamily,
  joinFamily,
  todayTasks,
  checkIn,
  reviewTask,
  pointsAccount,
  pointsDetails,
  goods,
  exchangeGoods,
  exchanges,
  goals,
  overview
};
