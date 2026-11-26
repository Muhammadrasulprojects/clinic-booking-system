import { Component } from 'react'
import { t } from '../i18n/index.js'

/**
 * Sahifada kutilmagan xato bo'lsa, butun ekran oq bo'lib qolmasin: xabar va "Qayta yuklash" ko'rsatiladi,
 * menyu ishlashda davom etadi. resetKey o'zgarsa (boshqa sahifaga o'tilsa), xato holati tozalanadi.
 */
export default class ErrorBoundary extends Component {
  constructor(props) {
    super(props)
    this.state = { error: null }
  }

  static getDerivedStateFromError(error) {
    return { error }
  }

  componentDidCatch(error, info) {
    console.error('Sahifada xato:', error, info?.componentStack)
  }

  componentDidUpdate(prev) {
    if (prev.resetKey !== this.props.resetKey && this.state.error) this.setState({ error: null })
  }

  render() {
    if (!this.state.error) return this.props.children
    return (
      <div className="container page">
        <div className="alert alert-error" role="alert">
          <strong>{t("Sahifada kutilmagan xato yuz berdi.")}</strong>
          <div className="small">{String(this.state.error?.message ?? this.state.error)}</div>
        </div>
        <button type="button" className="btn btn-primary" onClick={() => window.location.reload()}>
          {t("Qayta yuklash")}
        </button>
      </div>
    )
  }
}
