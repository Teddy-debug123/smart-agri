// 各业务接口集中在这里，视图组件只管调方法，不关心 URL 细节
import { request } from './http';
import { SVC } from '../config';
import { auth } from '../store/auth';

function qs(params = {}) {
  const sp = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== null && v !== '') sp.set(k, v);
  });
  const s = sp.toString();
  return s ? `?${s}` : '';
}

/* ---------- agri-user :8081 ---------- */
export const login = (username, password) =>
  request('/users/login', { base: SVC.user, method: 'POST', body: { username, password } });

export const register = (body) => request('/users/register', { base: SVC.user, method: 'POST', body });
export const refreshToken = (token) =>
  request('/users/refresh', { base: SVC.user, method: 'POST', body: { refreshToken: token } });
export const logout = () =>
  request('/users/logout', {
    base: SVC.user,
    method: 'POST',
    body: {},
    headers: { 'X-Refresh-Token': auth.refreshToken || '' }
  });
export const getMe = () => request('/users/me', { base: SVC.user });
export const changePassword = (body) =>
  request('/users/password', { base: SVC.user, method: 'PUT', body });
export const requestResetCode = (username) =>
  request('/users/password/reset-code', { base: SVC.user, method: 'POST', body: { username } });
export const resetPassword = (body) =>
  request('/users/password/reset', { base: SVC.user, method: 'POST', body });
export const oauthProviders = () => request('/users/oauth/providers', { base: SVC.user });
export const oauthAuthorize = (provider, bind = false) =>
  request(`/users/oauth/${provider}/authorize${bind ? '?bind=true' : ''}`, { base: SVC.user });
export const oauthCallback = (provider, body) =>
  request(`/users/oauth/${provider}/callback`, { base: SVC.user, method: 'POST', body });
export const oauthUnbind = (provider) =>
  request(`/users/oauth/${provider}`, { base: SVC.user, method: 'DELETE' });
export const oauthBindings = () => request('/users/oauth/bindings', { base: SVC.user });

export const getCurrentUser = () => request('/users/current', { base: SVC.user });
export const myFarmTasks = (userId, status) =>
  request(`/users/tasks${qs({ userId, status })}`, { base: SVC.user });
export const finishFarmTask = (id) =>
  request(`/users/tasks/${id}/finish`, { base: SVC.user, method: 'POST', body: {} });

/* ---------- agri-farm :8082 ---------- */
export const listFarms = (params = {}) => request(`/farms${qs(params)}`, { base: SVC.farm });
export const getFarm = (id) => request(`/farms/${id}`, { base: SVC.farm });
export const createFarm = (body) => request('/farms', { base: SVC.farm, method: 'POST', body });
export const updateFarm = (id, body) => request(`/farms/${id}`, { base: SVC.farm, method: 'PUT', body });
export const deleteFarm = (id) => request(`/farms/${id}`, { base: SVC.farm, method: 'DELETE' });
export const farmStats = (userId) => request(`/farms/stats/overview${qs({ userId })}`, { base: SVC.farm });

export const listBatches = (farmId) => request(`/farms/${farmId}/batches`, { base: SVC.farm });
export const listBatchesAll = (params = {}) => request(`/batches${qs(params)}`, { base: SVC.farm });
export const createBatch = (body) => request('/batches', { base: SVC.farm, method: 'POST', body });
export const updateBatch = (id, body) => request(`/batches/${id}`, { base: SVC.farm, method: 'PUT', body });
export const deleteBatch = (id) => request(`/batches/${id}`, { base: SVC.farm, method: 'DELETE' });
export const harvestBatch = (id, body = {}) =>
  request(`/batches/${id}/harvest`, { base: SVC.farm, method: 'POST', body });

/* ---------- agri-device :8083 ---------- */
export const listDevices = (farmId) =>
  request(`/devices${farmId ? `?farmId=${farmId}` : ''}`, { base: SVC.device });
export const updateDeviceStatus = (id, status) =>
  request(`/devices/${id}/status?status=${status}`, { base: SVC.device, method: 'PUT' });
export const heartbeat = (deviceNo) =>
  request(`/devices/${deviceNo}/heartbeat`, { base: SVC.device, method: 'POST' });

/* ---------- agri-resource :8084（兼容原 /data/** 契约） ---------- */
export const latestData = (farmId) => request(`/data/latest?farmId=${farmId}`, { base: SVC.data });
export const dailyAvg = (farmId, metric, days = 7) =>
  request(`/data/stats/daily?farmId=${farmId}&metric=${encodeURIComponent(metric)}&days=${days}`, {
    base: SVC.data
  });
export const dataSummary = (farmId) => request(`/data/stats/summary?farmId=${farmId}`, { base: SVC.data });
export const reportData = (body) => request('/data/report', { base: SVC.data, method: 'POST', body });

export const listParcels = (params = {}) =>
  request(`/api/v1/parcels${qs({ page: 1, size: 12, ...params })}`, { base: SVC.resource });
export const getParcel = (id) => request(`/api/v1/parcels/${id}`, { base: SVC.resource });
export const createParcel = (body) => request('/api/v1/parcels', { base: SVC.resource, method: 'POST', body });
export const updateParcel = (id, body) =>
  request(`/api/v1/parcels/${id}`, { base: SVC.resource, method: 'PUT', body });
export const getParcelBaseline = (id) => request(`/api/v1/parcels/${id}/baseline`, { base: SVC.resource });
export const listParcelSnapshots = (id, limit = 8) =>
  request(`/api/v1/parcels/${id}/snapshots?limit=${limit}`, { base: SVC.resource });
export const createParcelSnapshot = (id) =>
  request(`/api/v1/parcels/${id}/snapshots`, { base: SVC.resource, method: 'POST' });
export const getParcelSuitability = (id) => request(`/api/v1/parcels/${id}/suitability`, { base: SVC.resource });
export const listSoilProfiles = (params = {}) =>
  request(`/api/v1/soil-profiles${qs({ page: 1, size: 10, ...params })}`, { base: SVC.resource });
export const listWeatherObservations = (params = {}) =>
  request(`/api/v1/weather-observations${qs({ page: 1, size: 10, ...params })}`, { base: SVC.resource });
export const listMetricDefinitions = () => request('/api/v1/metric-definitions', { base: SVC.resource });

/* ---------- agri-suitability :8087 ---------- */
export const listAssessments = (params = {}) =>
  request(`/api/v1/suitability/assessments${qs({ page: 1, size: 8, ...params })}`, { base: SVC.suitability });
export const getAssessment = (id) => request(`/api/v1/suitability/assessments/${id}`, { base: SVC.suitability });
export const getLatestAssessment = (parcelId) =>
  request(`/api/v1/suitability/parcels/${parcelId}/latest`, { base: SVC.suitability });
export const assessParcel = ({ parcelId, cropName, force = true, idempotencyKey } = {}) =>
  request('/api/v1/suitability/assessments', {
    base: SVC.suitability,
    method: 'POST',
    body: { parcelId, cropName, force },
    headers: idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : undefined
  });
export const assessBatch = ({ parcelIds, cropName, force = true } = {}) =>
  request('/api/v1/suitability/assessments/batch', {
    base: SVC.suitability,
    method: 'POST',
    body: { parcelIds, cropName, force }
  });
export const getZoning = (parcelId) =>
  request(`/api/v1/suitability/parcels/${parcelId}/zoning`, { base: SVC.suitability });
export const listSuitabilityRisks = (parcelId) =>
  request(`/api/v1/suitability/parcels/${parcelId}/risks`, { base: SVC.suitability });
export const listCrops = () => request('/api/v1/suitability/crops', { base: SVC.suitability });
export const getSuitabilityOverview = () =>
  request('/api/v1/suitability/stats/overview', { base: SVC.suitability });

/* ---------- agri-alert :8085 ---------- */
export const listRules = (params = {}) => request(`/alerts/rules${qs(params)}`, { base: SVC.alert });
export const listRecords = (params = {}) => request(`/alerts/records${qs(params)}`, { base: SVC.alert });
export const handleRecord = (id, handler) =>
  request(`/alerts/records/${id}/handle?handler=${encodeURIComponent(handler)}`, {
    base: SVC.alert,
    method: 'POST'
  });
export const runCheck = (farmId) =>
  request(`/alerts/check?farmId=${farmId}`, { base: SVC.alert, method: 'POST' });
export const runDeviceCheck = (farmId) =>
  request(`/alerts/check-device?farmId=${farmId}`, { base: SVC.alert, method: 'POST' });
export const runCheckAll = (farmId) =>
  request(`/alerts/check-all?farmId=${farmId}`, { base: SVC.alert, method: 'POST' });

/* ---------- agri-market :8086 ---------- */
export const listProducts = () => request('/products', { base: SVC.market });
export const createProduct = (body) => request('/products', { base: SVC.market, method: 'POST', body });

/** 立即下单：requestId 作为幂等键；receiver 为 { name, phone, address }，下单必填 */
export const createOrder = (productId, quantity, requestId, receiver = {}) =>
  request('/orders', {
    base: SVC.market,
    method: 'POST',
    body: {
      productId,
      quantity,
      receiverName: receiver.name,
      receiverPhone: receiver.phone,
      receiverAddress: receiver.address
    },
    headers: requestId ? { 'X-Request-Id': requestId } : undefined
  });

export const listOrders = (buyerId) =>
  request(`/orders${buyerId ? `?buyerId=${buyerId}` : ''}`, { base: SVC.market });
export const marketSummary = () => request('/market/summary', { base: SVC.market });

/* ---------- agri-stress :8088 ---------- */
export const stressTimeline = (parcelId, hours = 48) =>
  request(`/api/v1/stress/parcels/${parcelId}/timeline?hours=${hours}`, { base: SVC.stress });
export const diagnoseStress = (body) =>
  request('/api/v1/stress/diagnoses', { base: SVC.stress, method: 'POST', body });
export const listStressDiagnoses = (params = {}) =>
  request(`/api/v1/stress/diagnoses${qs({ page: 1, size: 8, ...params })}`, { base: SVC.stress });
export const stressDiagnosisDetail = (id) => request(`/api/v1/stress/diagnoses/${id}`, { base: SVC.stress });
export const getStressLatest = (parcelId) =>
  request(`/api/v1/stress/parcels/${parcelId}/latest`, { base: SVC.stress });
export const listStressPrescriptions = (parcelId) =>
  request(`/api/v1/stress/parcels/${parcelId}/prescriptions`, { base: SVC.stress });
export const dispatchPrescription = (id, userId) =>
  request(`/api/v1/stress/prescriptions/${id}/dispatch${userId ? `?userId=${userId}` : ''}`, {
    base: SVC.stress,
    method: 'POST'
  });
export const stressOverview = () => request('/api/v1/stress/stats/overview', { base: SVC.stress });
export const stressTolerances = () => request('/api/v1/stress/tolerances', { base: SVC.stress });

/* ---------- agri-env-forecast :8089 ---------- */
export const createForecastTask = (body) =>
  request('/api/v1/forecast/tasks', { base: SVC.forecast, method: 'POST', body });
export const getForecastTask = (id) => request(`/api/v1/forecast/tasks/${id}`, { base: SVC.forecast });
export const listForecastTasks = (params = {}) =>
  request(`/api/v1/forecast/tasks${qs({ page: 1, size: 8, ...params })}`, { base: SVC.forecast });
export const getLatestForecast = (parcelId) =>
  request(`/api/v1/forecast/parcels/${parcelId}/latest`, { base: SVC.forecast });
export const previewForecastPlan = (id) =>
  request(`/api/v1/forecast/plans/${id}/preview`, { base: SVC.forecast, method: 'POST' });
export const applyForecastPlan = (id) =>
  request(`/api/v1/forecast/plans/${id}/apply`, { base: SVC.forecast, method: 'POST' });
export const forecastOverview = () => request('/api/v1/forecast/stats/overview', { base: SVC.forecast });
export const forecastConfig = () => request('/api/v1/forecast/config', { base: SVC.forecast });

/* ---------- 沙盒推演：自定义序列直接计算，不落库 ---------- */
export const simulateForecast = (payload) =>
  request('/api/v1/forecast/simulate', { base: SVC.forecast, method: 'POST', body: payload });
export const adhocDiagnose = (payload) =>
  request('/api/v1/stress/diagnose/adhoc', { base: SVC.stress, method: 'POST', body: payload });

/* ---------- agri-meteo :8090 区域气象中台 ---------- */
/** 城市/区县模糊检索；传 lat/lon 时做经纬度回填 */
export const meteoResolve = (params = {}) =>
  request(`/api/v1/meteo/resolve${qs({ limit: 8, ...params })}`, { base: SVC.meteo });
/** 首屏快照：实况 + 历史 + 预报 + 逐日 */
export const meteoSnapshot = (params = {}) =>
  request(`/api/v1/meteo/snapshot${qs(params)}`, { base: SVC.meteo });
export const meteoHistory = (params = {}) =>
  request(`/api/v1/meteo/history${qs(params)}`, { base: SVC.meteo });
export const meteoForecast = (params = {}) =>
  request(`/api/v1/meteo/forecast${qs(params)}`, { base: SVC.meteo });
export const meteoDaily = (params = {}) =>
  request(`/api/v1/meteo/daily${qs(params)}`, { base: SVC.meteo });
/** 大田样本：区域气象换算成 TEMP/HUMIDITY/SOIL_MOISTURE/LIGHT */
export const meteoFieldSeries = (params = {}) =>
  request(`/api/v1/meteo/field-series${qs(params)}`, { base: SVC.meteo });
/** 推演边界修正：用区域气象修正预胁迫概率并取回预案气象联动备注 */
export const meteoAdjustBoundary = (payload) =>
  request('/api/v1/meteo/boundary/adjust', { base: SVC.meteo, method: 'POST', body: payload });

/* ---------- 商城购物车与订单付款 ---------- */
/** 订单付款：把勾选的待付款订单改成已付款，payMethod 记录支付宝 / 微信 */
export const payOrders = (buyerId, orderIds, payMethod) =>
  request(`/orders/pay${buyerId ? `?buyerId=${buyerId}` : ''}`, {
    base: SVC.market,
    method: 'POST',
    body: { orderIds, payMethod }
  });

/* 购物车 */
export const listCart = (buyerId) =>
  request(`/cart${buyerId ? `?buyerId=${buyerId}` : ''}`, { base: SVC.market });

export const addToCart = (productId, quantity, buyerId) =>
  request('/cart/items', { base: SVC.market, method: 'POST', body: { productId, quantity, buyerId } });

export const updateCartItem = (id, quantity, buyerId) =>
  request(`/cart/items/${id}?quantity=${quantity}${buyerId ? `&buyerId=${buyerId}` : ''}`, {
    base: SVC.market,
    method: 'PUT'
  });

export const removeCartItem = (id, buyerId) =>
  request(`/cart/items/${id}${buyerId ? `?buyerId=${buyerId}` : ''}`, {
    base: SVC.market,
    method: 'DELETE'
  });

export const clearCart = (buyerId) =>
  request(`/cart${buyerId ? `?buyerId=${buyerId}` : ''}`, { base: SVC.market, method: 'DELETE' });

/** 购物车结算：requestId 是整批结算的幂等键；itemIds 表示只结算勾选的条目，receiver 为收货信息 */
export const checkoutCart = (buyerId, requestId, itemIds, receiver = {}) => {
  const body = {
    receiverName: receiver.name,
    receiverPhone: receiver.phone,
    receiverAddress: receiver.address
  };
  if (itemIds && itemIds.length) body.itemIds = itemIds;
  return request(`/cart/checkout${buyerId ? `?buyerId=${buyerId}` : ''}`, {
    base: SVC.market,
    method: 'POST',
    headers: requestId ? { 'X-Request-Id': requestId } : undefined,
    body
  });
};
