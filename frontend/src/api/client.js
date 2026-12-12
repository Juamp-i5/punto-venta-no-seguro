import axios from 'axios'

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
