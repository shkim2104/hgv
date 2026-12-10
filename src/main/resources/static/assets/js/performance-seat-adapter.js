

const VENUE_TO_LAYOUT = {
    CHAPEL: 'theater',
    AUDITORIUM: 'theater',
    STUDENT_RESTAURANT_104: 'theater',
    OTHER: 'theater'
};

const VENUE_NAMES = {
    CHAPEL: '효암채플',
    AUDITORIUM: '오석관 대강당',
    STUDENT_RESTAURANT_104: '학관 104호',
    OTHER: '기타 장소'
};

// 포스터 기능 구현 전 임시 이미지
const DEFAULT_IMAGE = 'data:image/svg+xml,' + encodeURIComponent(
    '<svg xmlns="http://www.w3.org/2000/svg" width="240" height="320">' +
    '<rect width="240" height="320" fill="#1d2b48"/>' +
    '<text x="120" y="150" font-size="20" fill="white" text-anchor="middle">HANDONG</text>' +
    '<text x="120" y="180" font-size="20" fill="white" text-anchor="middle">CLUBBOX</text>' +
    '</svg>'
);

export async function loadDbSeatContext(
    performanceId,
    requestedSessionId
) {
    // 기존 로컬 공연은 기존 방식 유지
    if (!/^[1-9]\d*$/.test(String(performanceId ?? ''))) {
        return null;
    }

    // 실제 DB 공연 정보 조회
    const response = await fetch(
        `/api/performances/${encodeURIComponent(performanceId)}`,
        {
            credentials: 'same-origin',
            headers: {
                Accept: 'application/json'
            }
        }
    );

    if (!response.ok) {
        throw new Error(
            `공연 정보를 불러올 수 없습니다. (${response.status})`
        );
    }

    const data = await response.json();

    // DB 회차 목록
    const sessions = (data.sessions ?? [])
        .filter(s =>
            s.id != null &&
            typeof s.startAt === 'string'
        )
        .sort((a, b) =>
            a.startAt.localeCompare(b.startAt)
        );

    // 회차를 날짜별로 묶기
    const grouped = new Map();

    for (const s of sessions) {
        const date = s.startAt.slice(0, 10);
        const time = s.startAt.slice(11, 16);

        if (!grouped.has(date)) {
            grouped.set(date, []);
        }

        grouped.get(date).push({
            id: String(s.id),
            label: `${s.sessionNo}공`,
            time
        });
    }

    // 선택한 회차 ID
    const sessionId = String(
        requestedSessionId || sessions[0]?.id || ''
    );

    if (!sessions.some(s => String(s.id) === sessionId)) {
        throw new Error(
            '이 공연에서 선택한 회차를 찾을 수 없습니다.'
        );
    }

    return {
        performance: {
            id: String(data.id),
            title: data.title,
            clubName: data.clubName,
            venueName: data.venueName,
            venueDisplayName:
                VENUE_NAMES[data.venueName] ?? data.venueName,
            venueId:
                VENUE_TO_LAYOUT[data.venueName] ?? 'chapel',
            image: DEFAULT_IMAGE,

            dates: [...grouped].map(
                ([date, daySessions]) => ({
                    date,
                    sessions: daySessions
                })
            )
        },

        sessionId,

        dbSession: {
            sessionId: Number(sessionId),
            price: Number(data.price)
        }
    };
}
