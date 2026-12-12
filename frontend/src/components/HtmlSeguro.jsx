import DOMPurify from 'dompurify'

// Equivalente a SanitizadorHtml.limpiarRico del backend: formato, bloques y enlaces
const CONFIG = {
  ALLOWED_TAGS: [
    'b', 'strong', 'i', 'em', 'u', 's', 'strike', 'sup', 'sub', 'ins', 'del', 'code', 'tt', 'small', 'big', 'span', 'br',
    'p', 'div', 'h1', 'h2', 'h3', 'h4', 'h5', 'h6', 'ul', 'ol', 'li', 'blockquote', 'a',
  ],
  ALLOWED_ATTR: ['href'],
  ALLOWED_URI_REGEXP: /^(https?:|mailto:)/i,
}

export default function HtmlSeguro({ html, como: Etiqueta = 'span' }) {
  return <Etiqueta dangerouslySetInnerHTML={{ __html: DOMPurify.sanitize(html ?? '', CONFIG) }} />
}
