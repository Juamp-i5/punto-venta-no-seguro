import axios from 'axios'

// VULNERABILIDAD: la cookie de sesion se envia sin restricciones y no hay
// ninguna validacion de la respuesta antes de usarla
const cliente = axios.create({
  baseURL: '/api',
  withCredentials: true,
  // DEFENSA (CSRF): la SPA lee la cookie XSRF-TOKEN y la devuelve en la
  // cabecera X-XSRF-TOKEN para que Spring valide las peticiones de estado.
  xsrfCookieName: 'XSRF-TOKEN',
  xsrfHeaderName: 'X-XSRF-TOKEN',
  timeout: 15000,
})

export default cliente
