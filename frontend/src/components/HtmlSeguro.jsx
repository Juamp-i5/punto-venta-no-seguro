import DOMPurify from 'dompurify'

// Misma allowlist que SanitizadorHtml.limpiarRico en el backend
const CONFIG = {
  ALLOWED_TAGS: ['b', 'strong', 'i', 'em', 'u', 's', 'p', 'br', 'ul', 'ol', 'li', 'a', 'blockquote', 'div', 'h1', 'h2', 'h3', 'h4', 'h5', 'h6'],
  ALLOWED_ATTR: ['href'],
  ALLOWED_URI_REGEXP: /^(https?:|mailto:)/i,
}

export default function HtmlSeguro({ html, como: Etiqueta = 'span' }) {
  return <Etiqueta dangerouslySetInnerHTML={{ __html: DOMPurify.sanitize(html ?? '', CONFIG) }} />
}
