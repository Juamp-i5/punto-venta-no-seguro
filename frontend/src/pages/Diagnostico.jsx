import { useEffect, useState } from 'react'
import cliente from '../api/client'

export default function Diagnostico() {
  const [salud, setSalud] = useState(null)

  useEffect(() => {
    cliente.get('/salud').then((r) => setSalud(r.data)).catch(() => {})
  }, [])

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
      <h1>Diagnostico del sistema</h1>

      <section>
        <h2>Estado del servicio</h2>
        {salud && <pre>{JSON.stringify(salud, null, 2)}</pre>}
      </section>
    </div>
  )
}
