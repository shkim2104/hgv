
const form = document.getElementById("profile-setup-form");
const studentInput = document.getElementById("student-id");
const clubSelect = document.getElementById("club-id");
const noClubCheckbox = document.getElementById("no-club");
const errorMessage = document.getElementById("setup-error");
const submitButton = document.getElementById("setup-submit");

const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;

function showError(message) {
    errorMessage.textContent = message;
    errorMessage.hidden = false;
}

function clearError() {
    errorMessage.textContent = "";
    errorMessage.hidden = true;
}

// 소속 동아리 없음 체크박스
noClubCheckbox.addEventListener("change", () => {
    if (noClubCheckbox.checked) {
        clubSelect.value = "";
        clubSelect.disabled = true;
    } else {
        clubSelect.disabled = false;
    }

    clearError();
});

// 동아리 선택
clubSelect.addEventListener("change", () => {
    if (clubSelect.value !== "") {
        noClubCheckbox.checked = false;
    }

    clearError();
});

// 현재 로그인한 사용자 확인
async function initialize() {
    clearError();

    const response = await fetch("/auth/me", {
        method: "GET",
        credentials: "same-origin"
    });

    if (response.status === 401 || response.status === 403) {
        window.location.replace("/login.html");
        return;
    }

    if (!response.ok) {
        throw new Error("사용자 정보를 불러오지 못했습니다.");
    }

    const user = await response.json();

    // 이미 회원정보 등록을 완료한 사용자
    if (user.studentId != null) {
        window.location.replace("/mypage.html");
    }
}

// 회원정보 등록
form.addEventListener("submit", async (event) => {
    event.preventDefault();
    clearError();

    const studentId = studentInput.value.trim();

    // 학번 검증
    if (!/^[0-9]{8}$/.test(studentId)) {
        showError("학번은 숫자 8자리로 입력해 주세요.");
        studentInput.focus();
        return;
    }

    // 동아리 ID
    let clubId = null;

    if (!noClubCheckbox.checked && clubSelect.value !== "") {
        clubId = Number(clubSelect.value);
    }

    const headers = {
        "Content-Type": "application/json"
    };

    // CSRF 토큰 설정
    if (csrfToken && csrfHeader) {
        headers[csrfHeader] = csrfToken;
    }

    submitButton.disabled = true;
    submitButton.textContent = "등록 중...";

    try {
        const response = await fetch("/auth/profile", {
            method: "POST",
            headers,
            credentials: "same-origin",
            body: JSON.stringify({
                studentId,
                clubId
            })
        });

        if (response.status === 401 || response.status === 403) {
            throw new Error("로그인 상태 또는 요청 권한을 확인해 주세요.");
        }

        if (!response.ok) {
            let message = "회원정보 등록에 실패했습니다.";

            const contentType = response.headers.get("content-type") || "";

            if (contentType.includes("application/json")) {
                const data = await response.json();
                message = data.message || data.detail || message;
            }

            throw new Error(message);
        }

        // 회원정보 등록 성공
        window.location.replace("/mypage.html");

    } catch (error) {
        showError(error.message || "회원정보 등록 중 오류가 발생했습니다.");

    } finally {
        submitButton.disabled = false;
        submitButton.textContent = "회원정보 등록";
    }
});

// 페이지 초기화
initialize().catch((error) => {
    showError(error.message || "사용자 정보를 불러오지 못했습니다.");
});
