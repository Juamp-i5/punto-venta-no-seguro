import axios from 'axios'

// VULNERABILIDAD: la cookie de sesion se envia sin restricciones y no hay
// ninguna validacion de la respuesta antes de usarla
const cliente = axios.create({
  baseURL: '/api',
  withCredentials: true,
  timeout: 15000,
})

export default cliente
