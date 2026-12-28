package com.agri.contracts.event;

/**
 * 领域事件类型 / RabbitMQ 路由键常量
 */
public final class EventTypes {

    private EventTypes() {
    }

    /** 交换器：topic 类型 */
    public static final String EXCHANGE = "agri.domain.exchange";
    public static final String DLX = "agri.domain.dlx";

    /** 地块台账变更（新增/修改/删除/土壤/气象更新） */
    public static final String PARCEL_UPDATED = "resource.parcel.updated";
    /** 环境指标上报更新 */
    public static final String ENV_METRIC_UPDATED = "resource.env.updated";
    /** 适宜性评估完成 */
    public static final String SUITABILITY_EVALUATED = "suitability.evaluated";
    /** 适宜性风险预警 */
    public static final String RISK_WARNING = "suitability.risk.warning";
    /** 作物胁迫诊断完成 */
    public static final String STRESS_DIAGNOSED = "stress.diagnosed";
    /** 胁迫专项告警 */
    public static final String STRESS_ALERTED = "stress.alerted";
    /** 农事干预处方下发 */
    public static final String STRESS_PRESCRIPTION_DISPATCHED = "stress.prescription.dispatched";
    /** 环境推演任务完成 */
    public static final String FORECAST_COMPLETED = "forecast.completed";
    /** 环境调控预案下发 */
    public static final String FORECAST_PLAN_APPLIED = "forecast.plan.applied";
    /** 用户登录成功（全局登录态广播） */
    public static final String USER_LOGIN = "user.login";
    /** 用户退出登录 / 单点退出 */
    public static final String USER_LOGOUT = "user.logout";
    /** 第三方账号绑定变更 */
    public static final String USER_OAUTH_BOUND = "user.oauth.bound";

    public static final String SOURCE_RESOURCE = "agri-resource";
    public static final String SOURCE_SUITABILITY = "agri-suitability";
    public static final String SOURCE_STRESS = "agri-stress";
    public static final String SOURCE_FORECAST = "agri-env-forecast";
    public static final String SOURCE_USER = "agri-user";
}
