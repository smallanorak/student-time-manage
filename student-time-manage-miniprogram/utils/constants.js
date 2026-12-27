// 与后端枚举保持一致；取值以 docs/详细设计.md 为准。

// 成员角色
const ROLE = {
  PRIMARY_PARENT: 0,
  GUARDIAN_PARENT: 1,
  CHILD: 2
};

// 成员状态
const MEMBER_STATUS = {
  PENDING: 0,
  ACTIVE: 1,
  REMOVED: 2
};

// 任务实例状态
const TASK_STATUS = {
  NOT_STARTED: 0,
  REVIEWING: 1,
  DONE: 2,
  REJECTED: 3,
  OVERDUE: 4,
  LEAVE: 5,
  SKIPPED: 6,
  CANCELLED: 7
};

// 积分流水类型
const POINTS_CHANGE_TYPE = {
  TASK_DONE: 0,
  TASK_OVERTIME: 1,
  GOAL_REWARD: 2,
  GOODS_EXCHANGE: 3,
  PARENT_ADJUST: 4
};

// 兑换状态
const EXCHANGE_STATUS = {
  PENDING: 0,
  DELIVERED: 1,
  CANCELLED: 2
};

// 目标状态
const GOAL_STATUS = {
  NOT_ACHIEVED: 0,
  ACHIEVED: 1,
  FULFILLED: 2,
  CANCELLED: 3
};

// 模板周期类型
const CYCLE_TYPE = {
  ONCE: 0,
  WEEK_DAYS: 1,
  FIXED_DATE: 2
};

// 积分规则
const POINTS_RULE = {
  FULL_ON_TIME: 0,
  DISCOUNT_OVERTIME: 1,
  NO_POINTS_OVERTIME: 2
};

// 商品库存类型
const STOCK_TYPE = {
  UNLIMITED: 0,
  LIMITED: 1
};

// 目标类型
const GOAL_TYPE = {
  STREAK_DAYS: 0,
  COMPLETION_RATE: 1,
  NO_OVERTIME: 2
};

// 统计窗口
const WINDOW_TYPE = {
  ROLLING: 0,
  NATURAL_WEEK: 1,
  CUSTOM: 2
};

// 奖励类型
const REWARD_TYPE = {
  POINTS: 0,
  GOODS: 1
};

module.exports = {
  ROLE,
  MEMBER_STATUS,
  TASK_STATUS,
  POINTS_CHANGE_TYPE,
  EXCHANGE_STATUS,
  GOAL_STATUS,
  CYCLE_TYPE,
  POINTS_RULE,
  STOCK_TYPE,
  GOAL_TYPE,
  WINDOW_TYPE,
  REWARD_TYPE
};
