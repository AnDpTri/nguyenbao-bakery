const NET = {
  xoay: 'M4 12c0-2.2 3.6-4 8-4s8 1.8 8 4-3.6 4-8 4c-.9 0-1.700-.1-2.500-.2M11.500 13l-2.500 2.700 2.800 2.300', cong: 'M12 5v14M5 12h14', tru: 'M5 12h14',
  lai: 'M5 5v5h5M5.500 10a7 7 0 1 1-.5 4', dong: 'M6 6l12 12M18 6L6 18', goi: 'M6.500 4h3l1.500 4.500-2 1.500a11 11 0 0 0 5 5l1.500-2 4.500 1.500v3a2 2 0 0 1-2 2A15.500 15.500 0 0 1 4.500 6a2 2 0 0 1 2-2z',
}
export const Icon = ({ ten }: { ten: keyof typeof NET }) =>
  <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.800" strokeLinecap="round" strokeLinejoin="round" aria-hidden><path d={NET[ten]} /></svg>
