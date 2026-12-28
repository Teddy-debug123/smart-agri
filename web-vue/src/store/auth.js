import { reactive, watch } from 'vue';

const KEY = 'smart-agri-auth';

function load() {
  try {
    return JSON.parse(localStorage.getItem(KEY) || 'null');
  } catch (e) {
    return null;
  }
}

const saved = load();

export const auth = reactive({
  token: saved?.token || null,
  refreshToken: saved?.refreshToken || null,
  user: saved?.user || null
});

watch(
  () => [auth.token, auth.refreshToken, auth.user],
  () => {
    if (auth.token) {
      localStorage.setItem(
        KEY,
        JSON.stringify({ token: auth.token, refreshToken: auth.refreshToken, user: auth.user })
      );
    } else {
      localStorage.removeItem(KEY);
    }
  },
  { deep: true }
);

export function setAuth(token, user, refreshToken = null) {
  auth.token = token;
  auth.refreshToken = refreshToken;
  auth.user = user;
}

export function clearAuth() {
  auth.token = null;
  auth.refreshToken = null;
  auth.user = null;
}
