import { createContext, useContext, useEffect, useState } from 'react'
import cliente from '../api/client'

const ContextoAuth = createContext(null)

// El usuario vive solo en memoria: al recargar se recupera con /auth/yo usando
// la cookie HttpOnly, asi no queda nada sensible al alcance de un XSS.
const aUsuario = (data) => ({ username: data.username, authorities: data.autoridades })

// Borra lo que versiones anteriores dejaron guardado en el navegador
function limpiarDatosAntiguos() {
  localStorage.removeItem('pv_usuario')
  localStorage.removeItem('pv_cfg')
  document.cookie = 'pv_mail=; Max-Age=0; path=/'
  try {
    indexedDB.deleteDatabase('pv_cache')
  } catch {
    // sin IndexedDB no hay nada que borrar
  }
}

export function ProveedorAuth({ children }) {
  const [usuario, setUsuario] = useState(null)
  const [cargando, setCargando] = useState(true)

  useEffect(() => {
    limpiarDatosAntiguos()
    cliente
      .get('/auth/yo')
      .then((r) => {
        setUsuario(aUsuario(r.data))
      })
      .catch(() => {
        setUsuario(null)
      })
      .finally(() => setCargando(false))
  }, [])

  const login = async (username, password) => {
    const { data } = await cliente.post('/auth/login', { username, password })
    const sesion = aUsuario(data)
    setUsuario(sesion)
    return sesion
  }

  const logout = async () => {
    try {
      await cliente.post('/auth/logout')
    } finally {
      setUsuario(null)
    }
  }

  const esAdmin = () => (usuario?.authorities ?? []).some((a) => a.authority === 'ROL_ADMIN')

  return (
    <ContextoAuth.Provider value={{ usuario, cargando, login, logout, esAdmin }}>
      {children}
    </ContextoAuth.Provider>
  )
}

export function useAuth() {
  return useContext(ContextoAuth)
}