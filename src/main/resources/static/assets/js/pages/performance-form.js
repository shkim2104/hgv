import {
    renderHeader,
    renderFooter
} from '../ui.js';

// ==========================================
// 1. 공통 헤더 / 푸터
// ==========================================

renderHeader('mypage');
renderFooter();


// ==========================================
// 2. HTML 요소
// ==========================================

const form = document.querySelector('#performance-form');

const dateList = document.querySelector('#pf-date-list');
const addDateButton = document.querySelector('#pf-add-date');
const hiddenSessions = document.querySelector('#pf-hidden-sessions');

const errorBox = document.querySelector('#pf-form-error');

const dateCount = document.querySelector('#pf-date-count');
const sessionCount = document.querySelector('#pf-session-count');

const submitButton = document.querySelector('#pf-submit');

const editMode = form.dataset.editMode === 'true';

// 수정 화면의 POST 주소
if (editMode) {
    form.action = window.location.pathname;
}

let groupSequence = 0;


// ==========================================
// 3. 오류 메시지
// ==========================================

function showError(message, element) {

    errorBox.textContent = message;
    errorBox.hidden = false;

    if (element) {
        element.focus();
    }

    errorBox.scrollIntoView({
        behavior: 'smooth',
        block: 'center'
    });
}

function hideError() {
    errorBox.hidden = true;
    errorBox.textContent = '';
}


// ==========================================
// 4. 날짜 및 회차 개수 업데이트
// ==========================================

function updateCounts() {

    const uniqueDates = new Set(
        [...dateList.querySelectorAll('.pf-day-input')]
            .map(input => input.value)
            .filter(Boolean)
    );

    dateCount.textContent = uniqueDates.size;

    sessionCount.textContent =
        dateList.querySelectorAll('.pf-time-row').length;

    for (const card of dateList.querySelectorAll('.pf-day-card')) {

        card.querySelectorAll('.pf-time-row')
            .forEach((row, index) => {

                row.querySelector('.pf-slot-number')
                    .textContent = editMode ? '회차' : `${index + 1}공`;
            });

        card.querySelector('.pf-day-total').textContent =
            `${card.querySelectorAll('.pf-time-row').length}회차`;
    }
}


// ==========================================
// 5. 회차 추가
// ==========================================

function addTime(
    card,
    {
        time = '',
        id = null,
        originalStartAt = ''
    } = {}
) {

    const row = document.createElement('div');

    row.className = 'pf-time-row';

    row.dataset.sessionId = id ?? '';
    row.dataset.originalStartAt = originalStartAt;

    row.innerHTML = `
        <span class="pf-slot-number">
            1공
        </span>

        <label class="pf-time-field">
            <span class="pf-sr-only">
                회차 시작 시각
            </span>

            <input
                class="pf-input pf-time-input"
                type="time"
                step="60"
                required
            >
        </label>

        <button
            class="pf-delete-small"
            type="button"
            aria-label="회차 삭제">
            삭제
        </button>
    `;

    const timeInput = row.querySelector('input');

    timeInput.value = time;

    // 수정 화면에서는 삭제 불가
    row.querySelector('.pf-delete-small').hidden = editMode;

    row.querySelector('.pf-delete-small')
        .addEventListener('click', () => {

            if (editMode) return;

            if (
                row.dataset.sessionId &&
                !confirm(
                    '기존 회차를 삭제하도록 표시할까요? ' +
                    '저장 시 실제 삭제되며, 예매가 있는 회차는 ' +
                    '서버에서 삭제를 제한해야 합니다.'
                )
            ) {
                return;
            }

            row.remove();

            updateCounts();
            hideError();
        });

    card.querySelector('.pf-time-list')
        .appendChild(row);

    updateCounts();

    return row;
}


// ==========================================
// 6. 공연 날짜 추가
// ==========================================

function addDay(
    date = '',
    times = [{ time: '' }]
) {

    const card = document.createElement('section');

    card.className = 'pf-day-card';

    const groupId = ++groupSequence;

    card.innerHTML = `
        <div class="pf-day-top">

            <div class="pf-date-field">

                <label for="pf-date-${groupId}">
                    공연 날짜
                </label>

                <input
                    id="pf-date-${groupId}"
                    class="pf-input pf-day-input"
                    type="date"
                    required
                >

            </div>

            <div class="pf-day-actions">

                <span class="pf-day-total">
                    0회차
                </span>

                <button
                    class="pf-delete-small pf-remove-day"
                    type="button">
                    날짜 삭제
                </button>

            </div>

        </div>

        <div class="pf-time-list"></div>

        <button
            class="pf-add-time"
            type="button">
            + 이 날짜에 회차 추가
        </button>
    `;

    const dateInput = card.querySelector('.pf-day-input');

    dateInput.value = date;

    dateInput.addEventListener('change', () => {
        hideError();
        updateCounts();
    });

    // 수정 화면에서는 날짜 삭제 및 회차 추가 불가
    card.querySelector('.pf-remove-day').hidden = editMode;
    card.querySelector('.pf-add-time').hidden = editMode;

    card.querySelector('.pf-remove-day')
        .addEventListener('click', () => {

            if (editMode) return;

            const hasSaved = [
                ...card.querySelectorAll('.pf-time-row')
            ].some(row => Boolean(row.dataset.sessionId));

            if (
                hasSaved &&
                !confirm(
                    '기존 회차가 포함된 날짜입니다. ' +
                    '날짜와 회차를 삭제하도록 표시할까요?'
                )
            ) {
                return;
            }

            card.remove();

            updateCounts();
            hideError();
        });

    card.querySelector('.pf-add-time')
        .addEventListener('click', () => {

            if (editMode) return;

            const row = addTime(card);

            row.querySelector('input').focus();
        });

    dateList.appendChild(card);

    for (const entry of times) {
        addTime(card, entry);
    }

    updateCounts();

    return card;
}


// ==========================================
// 7. 수정 화면에서 기존 회차 불러오기
// ==========================================

function loadExistingSessions() {

    const elements = [
        ...document.querySelectorAll(
            '#pf-existing-sessions [data-start-at]'
        )
    ];

    const values = elements.map(element => {

        const raw = (
            element.dataset.startAt || ''
        ).replace(' ', 'T');

        const startAt = raw.slice(0, 16);

        return {
            date: startAt.slice(0, 10),
            time: startAt.slice(11, 16),
            id: element.dataset.sessionId || null,
            originalStartAt: startAt
        };

    }).filter(item => {

        return (
            /^\d{4}-\d\d-\d\d$/.test(item.date) &&
            /^\d\d:\d\d$/.test(item.time)
        );
    });

    values.sort((a, b) =>
        a.originalStartAt.localeCompare(b.originalStartAt)
    );

    if (!values.length) {
        if (!editMode) addDay();
        return;
    }

    // 수정 화면에서는 회차마다 날짜 카드를 따로 생성
    if (editMode) {
        for (const entry of values) {
            addDay(entry.date, [entry]);
        }
        return;
    }

    // 등록 화면에서는 날짜별로 묶기
    const grouped = new Map();

    for (const entry of values) {

        if (!grouped.has(entry.date)) {
            grouped.set(entry.date, []);
        }

        grouped.get(entry.date).push(entry);
    }

    for (const [date, times] of grouped) {
        addDay(date, times);
    }
}


// ==========================================
// 8. 새로운 공연 날짜 버튼
// ==========================================

addDateButton.hidden = editMode;

addDateButton.addEventListener('click', () => {

    if (editMode) return;

    const card = addDay();

    card.querySelector('.pf-day-input').focus();
});


// ==========================================
// 9. 회차 입력값 검사
// ==========================================

function collectAndValidate() {

    const cards = [
        ...dateList.querySelectorAll('.pf-day-card')
    ];

    if (!cards.length) {

        showError(
            '공연 날짜를 하나 이상 추가해 주세요.',
            addDateButton
        );

        return null;
    }

    const seenDates = new Set();
    const seenStarts = new Set();
    const sessions = [];

    for (const card of cards) {

        const dateInput =
            card.querySelector('.pf-day-input');

        const date = dateInput.value;

        if (!date) {

            showError(
                '모든 공연 날짜를 입력해 주세요.',
                dateInput
            );

            return null;
        }

        // 등록 화면에서만 중복 날짜 그룹 제한
        if (!editMode && seenDates.has(date)) {

            showError(
                '같은 날짜가 두 번 등록되어 있어요. ' +
                '한 날짜 안에 회차를 추가해 주세요.',
                dateInput
            );

            return null;
        }

        seenDates.add(date);

        const rows = [
            ...card.querySelectorAll('.pf-time-row')
        ];

        if (!rows.length) {

            showError(
                '각 날짜에는 회차가 하나 이상 필요해요.',
                card.querySelector('.pf-add-time')
            );

            return null;
        }

        const seenTimes = new Set();

        for (const row of rows) {

            const timeInput =
                row.querySelector('.pf-time-input');

            const time = timeInput.value;

            if (!time) {

                showError(
                    '회차 시작 시각을 입력해 주세요.',
                    timeInput
                );

                return null;
            }

            if (seenTimes.has(time)) {

                showError(
                    '같은 날짜에는 동일한 시작 시각을 ' +
                    '두 번 등록할 수 없어요.',
                    timeInput
                );

                return null;
            }

            seenTimes.add(time);

            const startAt = `${date}T${time}`;

            // 모든 회차에서 날짜+시간 중복 확인
            if (seenStarts.has(startAt)) {
                showError(
                    '같은 날짜와 시간의 회차가 중복되었습니다.',
                    timeInput
                );
                return null;
            }

            seenStarts.add(startAt);

            const dateValue = new Date(startAt);

            if (Number.isNaN(dateValue.getTime())) {

                showError(
                    '올바른 공연 날짜와 시간을 입력해 주세요.',
                    timeInput
                );

                return null;
            }

            // 수정하지 않은 기존 과거 회차는 유지 가능
            const unchangedExisting =
                editMode &&
                row.dataset.sessionId &&
                row.dataset.originalStartAt === startAt;

            if (
                !unchangedExisting &&
                dateValue.getTime() <= Date.now()
            ) {

                showError(
                    '새로 등록하거나 변경하는 회차는 ' +
                    '현재 시각 이후여야 해요.',
                    timeInput
                );

                return null;
            }

            sessions.push({
                id: row.dataset.sessionId || null,
                startAt
            });
        }
    }

    sessions.sort((a, b) =>
        a.startAt.localeCompare(b.startAt)
    );

    return sessions;
}


// ==========================================
// 10. Spring MVC 전달용 hidden input
// ==========================================

function appendHidden(name, value) {

    const input = document.createElement('input');

    input.type = 'hidden';
    input.name = name;
    input.value = value;

    hiddenSessions.appendChild(input);
}


// ==========================================
// 11. 폼 제출
// ==========================================

form.addEventListener('submit', event => {

    hideError();

    hiddenSessions.replaceChildren();

    const sessions = collectAndValidate();

    if (!sessions) {
        event.preventDefault();
        return;
    }

    sessions.forEach((session, index) => {

        appendHidden(
            `sessions[${index}].startAt`,
            session.startAt
        );

        if (session.id) {
            appendHidden(
                `sessions[${index}].id`,
                session.id
            );
        }
    });

    submitButton.disabled = true;

    submitButton.textContent =
        editMode ? '수정 중...' : '등록 중...';
});


// ==========================================
// 12. 포스터 업로드 미리보기
// ==========================================

const posterInput =
    document.querySelector('#poster');

const posterImage =
    document.querySelector('#pf-poster-image');

const posterEmpty =
    document.querySelector('#pf-poster-empty');

const posterInfo =
    document.querySelector('#pf-poster-info');

let previewUrl = null;

posterInput.addEventListener('change', () => {

    const file = posterInput.files?.[0];

    if (previewUrl) {
        URL.revokeObjectURL(previewUrl);
        previewUrl = null;
    }

    if (!file) {
        return;
    }

    const allowedTypes = [
        'image/jpeg',
        'image/png',
        'image/gif'
    ];

    if (
        !allowedTypes.includes(file.type) ||
        file.size > 10 * 1024 * 1024
    ) {

        posterInput.value = '';

        showError(
            '포스터는 JPG, PNG, GIF 형식의 ' +
            '10MB 이하 파일만 사용할 수 있어요.',
            posterInput
        );

        return;
    }

    previewUrl = URL.createObjectURL(file);

    posterImage.src = previewUrl;

    posterImage.classList.remove('pf-hidden');
    posterEmpty.classList.add('pf-hidden');

    posterInfo.textContent = file.name;

    hideError();
});

window.addEventListener('pagehide', () => {

    if (previewUrl) {
        URL.revokeObjectURL(previewUrl);
    }
});


// ==========================================
// 13. 최초 화면 생성
// ==========================================

loadExistingSessions();