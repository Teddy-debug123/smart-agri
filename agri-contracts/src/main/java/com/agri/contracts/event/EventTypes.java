package com.agri.contracts.event;

public final class EventTypes {

    private EventTypes() {
    }

    public static final String EXCHANGE = "agri.domain.exchange";
    public static final String DLX = "agri.domain.dlx";

    public static final String PARCEL_UPDATED = "resource.parcel.updated";

    public static final String ENV_METRIC_UPDATED = "resource.env.updated";

    public static final String SUITABILITY_EVALUATED = "suitability.evaluated";

    public static final String RISK_WARNING = "suitability.risk.warning";

    public static final String STRESS_DIAGNOSED = "stress.diagnosed";

    public static final String STRESS_ALERTED = "stress.alerted";

    public static final String STRESS_PRESCRIPTION_DISPATCHED = "stress.prescription.dispatched";

    public static final String FORECAST_COMPLETED = "forecast.completed";

    public static final String FORECAST_PLAN_APPLIED = "forecast.plan.applied";

    public static final String USER_LOGIN = "user.login";

    public static final String USER_LOGOUT = "user.logout";

    public static final String USER_OAUTH_BOUND = "user.oauth.bound";

    public static final String SOURCE_RESOURCE = "agri-resource";
    public static final String SOURCE_SUITABILITY = "agri-suitability";
    public static final String SOURCE_STRESS = "agri-stress";
    public static final String SOURCE_FORECAST = "agri-env-forecast";
    public static final String SOURCE_USER = "agri-user";
}
