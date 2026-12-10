/**
 * 비어 있는 프론트 저장소. 샘플 공연/예매 자동 생성 없음.
 * 임시 localStorage 기능은 서버 공연/예매 API 연동 전까지 화면 개발용으로만 사용.
 * 인증 상태는 localStorage가 아니라 GET /auth/me 서버 응답으로 확인.
 */
const K = { performances: 'clubbox_v2_performances' };
let currentUser = null;

export const VENUES = {
  chapel: { id:'chapel', name:'효암채플', rows:'ABCDEFGH'.split(''), columns:14 },
  auditorium: { id:'auditorium', name:'오석관 대강당', rows:'ABCDEFG'.split(''), columns:12 },
  theater: { id:'theater', name:'학생회관 소극장', rows:'ABCDEF'.split(''), columns:10 }
};

const parse = (key, fallback) => { try { const raw = localStorage.getItem(key); return raw ? JSON.parse(raw) : fallback; } catch { return fallback; } };
const put = (key, value) => localStorage.setItem(key, JSON.stringify(value));
export function getPerformances() { return parse(K.performances,[]); }
export function getPerformance(id) { return getPerformances().find(p=>p.id===id); }
export function savePerformance(item) {
  const items = getPerformances(); const idx = items.findIndex(p=>p.id===item.id);
  if (idx < 0) items.unshift(item); else items[idx]=item;
  put(K.performances, items); return item;
}
export function deletePerformance(id) {
  const hasReservations = getReservations().some(r=>r.performanceId===id && r.status==='CONFIRMED');
  if (hasReservations) throw new Error('예매 내역이 있는 공연은 삭제할 수 없습니다.');
  put(K.performances, getPerformances().filter(p=>p.id!==id));
}
// 실제 예약 목록 API가 아직 없으므로 브라우저에 가짜 예매를 만들지 않는다.
export function getReservations() { return []; }
export function getUser() { return currentUser; }
// 로그인 여부는 서버 세션에 있는 /auth/me 의 결과로만 판단한다.
export async function loadUser() {
  try {
    const res = await fetch('/auth/me', {
      credentials: 'same-origin',
      headers: { 'Accept': 'application/json' },
      redirect: 'manual'
    });
    if (!res.ok || res.type === 'opaqueredirect') {
      currentUser = null;
      return null;
    }
    const info = await res.json();
    currentUser = info && typeof info.id === 'number' && info.schoolEmail
      ? info : null;
    return currentUser;
  } catch {
    currentUser = null;
    return null;
  }
}
export function getVenue(id) { return VENUES[id]||VENUES.chapel; }
export function seatIds(venueId) {
  const v=getVenue(venueId); return v.rows.flatMap(row=>Array.from({length:v.columns},(_,i)=>`${row}${i+1}`));
}
export function locateSession(performance, sessionId) {
  if (!performance) return null;
  for (const day of performance.dates) for (const session of day.sessions) if (session.id===sessionId) return {date:day.date,session};
  return null;
}
export function takenSeats(performanceId, sessionId) {
  return getReservations().filter(r=>r.performanceId===performanceId && r.sessionId===sessionId && r.status==='CONFIRMED').flatMap(r=>r.seats);
}
export function remainingSeats(performance, sessionId) {
  const slot=locateSession(performance,sessionId); if (!slot) return 0;
  const invalid=new Set([...(slot.session.blocked||[]),...takenSeats(performance.id,sessionId)]);
  return seatIds(performance.venueId).filter(id=>!invalid.has(id)).length;
}
export function niceDate(date) {
  const [y,m,d]=date.split('-').map(Number); const weekdays=['일','월','화','수','목','금','토'];
  return `${y}.${String(m).padStart(2,'0')}.${String(d).padStart(2,'0')} (${weekdays[new Date(y,m-1,d).getDay()]})`;
}
export const shortDate = date => date.slice(5).replace('-','.');
export function getFirstSession(p) { const day=p?.dates?.[0]; return day?.sessions?.[0] ? {date:day.date, session:day.sessions[0]} : null; }
