import { Component } from 'react'

// DEFENSA: el error boundary nunca muestra ni registra la respuesta cruda del
// backend (stack trace, clase de la excepcion, mensaje de MySQL). Al usuario
// solo se le muestra un mensaje generico y, en consola, un resumen minimo.
export default class ErrorBoundary extends Component {
  constructor(props) {
    super(props)
    this.state = { error: null }
  }

  static getDerivedStateFromError(error) {
    return { error }
  }

  componentDidCatch(error) {
    // Solo en desarrollo, y sin el cuerpo de la respuesta del servidor
    if (import.meta.env.DEV) {
      const estado = error?.response?.status
      console.error('Error capturado en la interfaz', estado ? `(HTTP ${estado})` : '')
    }
  }

  render() {
    const { error } = this.state
    if (!error) return this.props.children

    return (
      <div style={{ padding: '2rem', fontFamily: 'system-ui, sans-serif' }}>
        <h1>Ocurrio un error</h1>
        <p>No se pudo completar la operacion. Intenta de nuevo o contacta al administrador.</p>
        <button onClick={() => window.location.reload()}>Recargar</button>
      </div>
    )
  }
}
