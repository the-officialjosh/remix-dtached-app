// Railway: set VITE_API_URL to your backend URL (e.g. https://backend-xxxx.up.railway.app)
// Local: defaults to '' so relative /api/ paths work with Nginx proxy
export const API_URL = `${import.meta.env.VITE_API_URL || ''}/api`;
