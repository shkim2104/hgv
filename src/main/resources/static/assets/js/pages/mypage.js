import {loadUser, niceDate} from '../store.js';
import {renderHeader, renderFooter, requireUser, icon, safe} from '../ui.js';

import {
    renderHeader,
    renderFooter,
    icon,
    safe
} from '../ui.js';

// ==========================================
// 1. 공통 헤더와 푸터
// ==========================================

renderHeader('mypage');
renderFooter();


// ==========================================
// 2. 공연장 이름
// ==========================================

const VENUE_NAMES = {
    CHAPEL: '효암채플',
    AUDITORIUM: '오석관 대강당',
    OTHER: '기타 장소'
};


// ==========================================
// 3. 내 예매 내역 조회
// ==========================================

async function renderReservations() {

    const list = document.querySelector('#reservation-list');

    if (!list) {
        return;
    }

    list.innerHTML =
        '<div class="empty-box">예매 내역을 불러오는 중...</div>';

    let items;

    try {

        const response = await fetch('/api/reservations/me', {
            method: 'GET',
            credentials: 'same-origin',
            headers: {
                'Accept': 'application/json'
            }
        });

        if (!response.ok) {
            throw new Error(
                `예매 내역을 불러오지 못했습니다. (${response.status})`
            );
        }

        items = await response.json();

    } catch (error) {

        list.innerHTML = `
            <div class="empty-box">
                ${safe(error.message)}
            </div>
        `;

        return;
    }

    // 예매 내역이 없는 경우
    if (!items.length) {

        list.innerHTML = `
            <div class="empty-box">
                아직 예매한 공연이 없습니다.
            </div>
        `;

        return;
    }
    list.innerHTML = items.map(r => {
        const [date, time] = r.startAt.split('T');
        const cancelled = r.status === 'CANCELLED';
        return `<article class="panel reservation-card">
            <div class="reservation-main">
                <h3>${safe(r.performanceTitle)}</h3>
                <div class="reservation-meta">${icon('calendar', 16)} ${niceDate(date)} · ${r.sessionNo}공 ${safe(time.slice(0, 5))}</div>
                <div class="reservation-meta">${icon('pin', 16)} 한동대학교 ${safe(VENUE_NAMES[r.venue] || r.venue)} · ${safe(r.clubName)}</div>
                <div class="reservation-meta">${icon('chair', 16)} ${r.seatCodes.map(safe).join(', ')} (${r.seatCodes.length}석) · ${Number(r.amount).toLocaleString('ko-KR')}원</div>
            </div>
            <div class="reservation-actions">
                <span class="status ${cancelled ? 'cancelled' : 'confirmed'}">${cancelled ? '예매 취소' : '예매 완료'}</span>
            </div>
        </article>`;
    }).join('');

    list.querySelectorAll('[data-cancel]').forEach(btn => btn.addEventListener('click', () => {
        const target = items.find(r => String(r.reservationId) === btn.dataset.cancel);
        const paid = Number(target?.amount) > 0;
        confirmDialog(`이 예매를 취소하시겠습니까?${paid ? ' 결제 금액은 환불됩니다.' : ''} 취소하면 좌석을 다른 사람이 예매할 수 있습니다.`, async () => {
            btn.disabled = true;
            try {
                await cancelReservation(btn.dataset.cancel);
                toast(paid ? '예매가 취소되고 결제가 환불되었습니다.' : '예매가 취소되었습니다.');
                renderReservations();
            } catch (e) {
                btn.disabled = false;
                toast(e.message, 'error');
            }
        }, '예매 취소');
    }));
}

// POST /api/reservations/{id}/cancel — 서버가 본인 예매인지 확인한 뒤 환불 + 좌석 반납
async function cancelReservation(reservationId) {
    const headers = {'Accept': 'application/json'};
    const token = document.querySelector('meta[name="_csrf"]')?.content;
    const header = document.querySelector('meta[name="_csrf_header"]')?.content;
    if (token && header) headers[header] = token;
    const res = await fetch(`/api/reservations/${encodeURIComponent(reservationId)}/cancel`, {
        method: 'POST', credentials: 'same-origin', headers
    });
    if (!res.ok) {
        let message = `예매 취소에 실패했습니다. (${res.status})`;
        try { message = (await res.json()).message || message; } catch { /* JSON 아님 */ }
        throw new Error(message);
    }
}


// ==========================================
// 4. 실행
// ==========================================

renderReservations();
