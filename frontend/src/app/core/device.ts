/**
 * Faut-il proposer l'interface mobile (/m) ?
 * Oui si l'application est lancée depuis l'écran d'accueil (PWA installée) ou si l'écran est étroit (téléphone).
 */
export function preferMobile(): boolean {
  try {
    const standalone = window.matchMedia('(display-mode: standalone)').matches
      || (navigator as Navigator & { standalone?: boolean }).standalone === true;
    return standalone || window.matchMedia('(max-width: 700px)').matches;
  } catch {
    return false;
  }
}

/** iPhone / iPad (y compris un iPad qui se présente comme un Mac). */
export function isIos(): boolean {
  const ua = navigator.userAgent;
  return /iPhone|iPad|iPod/.test(ua) || (ua.includes('Macintosh') && navigator.maxTouchPoints > 1);
}
