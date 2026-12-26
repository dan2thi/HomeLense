const icons = {
  download: <path d="M12 3v12m-4-4 4 4 4-4M4 16v4h16v-4" />,
  vehicle: <path d="M4 10l1.6-5A2 2 0 0 1 7.5 4h9a2 2 0 0 1 1.9 1L20 10M2 9l2 1h16l2-1M4 10l-1 2v6h18v-6l-1-2M4 18v2h3v-2m10 0v2h3v-2M6 14h2m8 0h2" />,
  sun: (
    <>
      <circle cx="12" cy="12" r="4" />
      <path d="M12 2v2m0 16v2M2 12h2m16 0h2M5 5l1.5 1.5m11 11L19 19m0-14-1.5 1.5m-11 11L5 19" />
    </>
  ),
  moon: <path d="M20.8 14.1A9 9 0 0 1 9.9 3.2 9 9 0 1 0 20.8 14.1Z" />,
  edit: <><path d="m15 5 4 4M4 16 16 4l4 4-12 12H4z"/></>,
  trash: <><path d="M4 6h16M9 6V3h6v3M6 6l1 15h10l1-15M10 10v7m4-7v7"/></>,
  palette: <><path d="M12 3a9 9 0 1 0 0 18c3 0 1-4 4-4h2a3 3 0 0 0 3-3v-2a9 9 0 0 0-9-9zM7 12h.1M9 7h.1m5-1h.1M18 10h.1"/></>,
  home: (
    <>
      <path d="M2 11 12 2l10 9M5 9v12h5v-7h4v7h5V9M16 5V3h3v5" />
    </>
  ),
  bell: (
    <>
      <path d="M4 17h16l-2-4V9a6 6 0 0 0-12 0v4zM10 20q2 3 4 0M12 1v2" />
    </>
  ),
  user: (
    <>
      <circle cx="12" cy="7" r="5" />
      <path d="M3 21q0-7 9-7t9 7z" />
    </>
  ),
  checklist: <path d="M9 6h11M9 12h11M9 18h11M3 6l1 1 2-2M3 12l1 1 2-2M3 18l1 1 2-2" />,
  bullets: <path d="M9 5h12M9 12h12M9 19h12M3 5h1M3 12h1M3 19h1" strokeWidth="2.4" />,
  numbers: <path d="M10 6h11M10 17h11M3 4l2-1v6M3 9h4M3 15a2 2 0 1 1 4 0c0 2-4 3-4 5h4" />,
  link: <path d="M10 13a5 5 0 0 0 7 .5l3-3a5 5 0 0 0-7-7L11 5.5M14 11a5 5 0 0 0-7-.5l-3 3a5 5 0 0 0 7 7l2-2" />,
  plus: (
    <>
      <path d="M5 12h14M12 5v14" />
    </>
  ),
  add: (
    <>
      <path d="M2 11 12 2l10 9M5 9v11h7m3-2h8m-4-4v8" />
    </>
  ),
  late: (
    <>
      <circle cx="12" cy="12" r="10" stroke="none" fill="currentColor" />
      <path stroke="#fff" d="M12 7v6m0 3v.1" />
    </>
  ),
  clock: (
    <>
      <circle cx="12" cy="12" r="9" />
      <path d="M12 6v6l4 2" />
    </>
  ),
  houses: (
    <>
      <path fill="currentColor" stroke="none" d="M1 11 9 4l8 7v10h-6v-7H7v7H1zm11-8h11v18h-4V10z" />
      <path d="M17 6h2.5m0 3h.3m0 3h.3" stroke="white" />
    </>
  ),
  care: (
    <>
      <path d="M3 5 12 1l9 4v7q0 7-9 11-9-4-9-11z" stroke="none" fill="currentColor" />
      <path d="m7 12 3 3 7-7" stroke="white" />
    </>
  ),
  image: (
    <>
      <rect x="3" y="4" width="18" height="16" rx="3" />
      <circle cx="15" cy="9" r="2" />
      <path d="m4 17 5-6 8 9m-2-3 3-3 3 3" />
    </>
  ),
  search: (
    <>
      <circle cx="10" cy="10" r="7" />
      <path d="m15 15 6 6" />
    </>
  ),
  back: (
    <>
      <path d="m15 5-7 7 7 7" />
    </>
  ),
}
export default function Icon({ name, size = 19 }) {
  return (
    <span data-icon={name}>
      <svg
        width={size}
        height={size}
        aria-hidden="true"
        viewBox="0 0 24 24"
        stroke="currentColor"
        strokeWidth={1.7}
        fill="none"
        strokeLinecap="round"
        strokeLinejoin="round"
      >
        {icons[name]}
      </svg>
    </span>
  )
}
