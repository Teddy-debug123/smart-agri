// 各业务接口集中在这里，视图组件只管调方法，不关心 URL 细节
import { request } from './http';
import { SVC } from '../config';

/* ---------- agri-user :8081 ---------- */
export const login = (username, password) =>
  request('/users/login', { base: SVC.user, method: 'POST', body: { username, password } });

export const getCurrentUser = () => request('/users/current', { base: SVC.user });

/* ---------- agri-farm :8082 ---------- */
export const listFarms = () => request('/farms', { base: SVC.farm });
export const listBatches = (farmId) => request(`/farms/${farmId}/batches`, { base: SVC.farm });
export const createBatch = (body) => request('/batches', { base: SVC.farm, method: 'POST', body });

/* ---------- agri-device :8083 ---------- */
export const listDevices = (farmId) =>
  request(`/devices${farmId ? `?farmId=${farmId}` : ''}`, { base: SVC.device });
export const updateDeviceStatus = (id, status) =>
  request(`/devices/${id}/status?status=${status}`, { base: SVC.device, method: 'PUT' });
export const heartbeat = (deviceNo) =>
  request(`/devices/${deviceNo}/heartbeat`, { base: SVC.device, method: 'POST' });

/* ---------- agri-data :8084 ---------- */
export const latestData = (farmId) => request(`/data/latest?farmId=${farmId}`, { base: SVC.data });
export const dailyAvg = (farmId, metric, days = 7) =>
  request(`/data/stats/daily?farmId=${farmId}&metric=${encodeURIComponent(metric)}&days=${days}`, {
    base: SVC.data
  });
export const dataSummary = (farmId) => request(`/data/stats/summary?farmId=${farmId}`, { base: SVC.data });
export const reportData = (body) => request('/data/report', { base: SVC.data, method: 'POST', body });

/* ---------- agri-alert :8085 ---------- */
export const listRules = () => request('/alerts/rules', { base: SVC.alert });
export const listRecords = () => request('/alerts/records', { base: SVC.alert });
export const handleRecord = (id, handler) =>
  request(`/alerts/records/${id}/handle?handler=${encodeURIComponent(handler)}`, {
    base: SVC.alert,
    method: 'POST'
  });
export const runCheck = (farmId) =>
  request(`/alerts/check?farmId=${farmId}`, { base: SVC.alert, method: 'POST' });

/* ---------- agri-market :8086 ---------- */
export const listProducts = () => request('/products', { base: SVC.market });

/** 立即下单：requestId 作为幂等键，同一次点击重发也只会成一单 */
export const createOrder = (productId, quantity, requestId) =>
  request('/orders', {
    base: SVC.market,
    method: 'POST',
    body: { productId, quantity },
    headers: requestId ? { 'X-Request-Id': requestId } : undefined
  });

export const listOrders = (buyerId) =>
  request(`/orders${buyerId ? `?buyerId=${buyerId}` : ''}`, { base: SVC.market });
export const marketSummary = () => request('/market/summary', { base: SVC.market });

/** 订单付款：把勾选的待付款订单改成已付款 */
export const payOrders = (buyerId, orderIds) =>
  request(`/orders/pay${buyerId ? `?buyerId=${buyerId}` : ''}`, {
    base: SVC.market,
    method: 'POST',
    body: { orderIds }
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

/** 购物车结算：requestId 是整批结算的幂等键；itemIds 传了表示只结算勾选的条目 */
export const checkoutCart = (buyerId, requestId, itemIds) =>
  request(`/cart/checkout${buyerId ? `?buyerId=${buyerId}` : ''}`, {
    base: SVC.market,
    method: 'POST',
    headers: requestId ? { 'X-Request-Id': requestId } : undefined,
    body: itemIds && itemIds.length ? { itemIds } : undefined
  });
