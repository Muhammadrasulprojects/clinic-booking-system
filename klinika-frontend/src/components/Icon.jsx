/**
 * Ingichka chiziqli belgilar (24x24, stroke). Faqat shu yerdagi nomlar: yangi belgi kerak bo'lsa, PATHS ga qo'shing.
 * Rang matndan olinadi (currentColor), o'lchami CSS'dan (.icon).
 */
const PATHS = {
  desk: 'M3 10h18M5 10v9M19 10v9M8 6h8l2 4H6l2-4Z',
  users: 'M16 19v-1a4 4 0 0 0-4-4H7a4 4 0 0 0-4 4v1M9.5 10a3 3 0 1 0 0-6 3 3 0 0 0 0 6ZM21 19v-1a4 4 0 0 0-3-3.9M15.5 4.1a3 3 0 0 1 0 5.8',
  cash: 'M3 7h18v10H3zM12 14.5a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5ZM6 10v.01M18 14v.01',
  flask: 'M9 3h6M10 3v6l-5 9a2 2 0 0 0 1.7 3h10.6a2 2 0 0 0 1.7-3l-5-9V3M7.5 15h9',
  heart: 'M12 20s-7-4.4-7-10a4 4 0 0 1 7-2.6A4 4 0 0 1 19 10c0 5.6-7 10-7 10Z',
  box: 'M3 7.5 12 3l9 4.5v9L12 21l-9-4.5v-9ZM3 7.5l9 4.5 9-4.5M12 12v9',
  calendar: 'M4 6h16v14H4zM4 10h16M8 3v4M16 3v4',
  screen: 'M3 5h18v11H3zM8 20h8M12 16v4',
  chart: 'M4 20V10M10 20V4M16 20v-7M22 20H2',
  inbox: 'M3 13h5l1.5 3h5L16 13h5M5 5h14l2 8v6H3v-6l2-8Z',
  wallet: 'M3 7h15a3 3 0 0 1 3 3v8H3V7ZM3 7l12-3v3M16 13.5h.01',
  pulse: 'M3 12h4l2-6 4 12 2-6h6',
  list: 'M9 6h12M9 12h12M9 18h12M4 6h.01M4 12h.01M4 18h.01',
  doctor: 'M12 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8ZM5 21v-2a5 5 0 0 1 5-5h4a5 5 0 0 1 5 5v2M12 15v4M10 17h4',
  tag: 'M3 12V4h8l10 10-8 8L3 12ZM7.5 8h.01',
  settings: 'M4 7h10M18 7h2M4 17h4M12 17h8M16 5v4M10 15v4',
  key: 'M14 10a4 4 0 1 0-4.9 3.9L4 19v2h3v-2h2v-2h2l1.1-1.1A4 4 0 0 0 14 10ZM15.5 8.5h.01',
  shield: 'M12 3 4 6v6c0 4.4 3.4 7.8 8 9 4.6-1.2 8-4.6 8-9V6l-8-3Z',
  server: 'M4 4h16v6H4zM4 14h16v6H4zM8 7h.01M8 17h.01',
  arrow: 'M5 12h14M13 6l6 6-6 6',
}

export default function Icon({ name, className = 'icon' }) {
  return (
    <svg className={className} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.6"
      strokeLinecap="round" strokeLinejoin="round" aria-hidden="true" focusable="false">
      <path d={PATHS[name]} />
    </svg>
  )
}
