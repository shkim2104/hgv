import {loadUser} from '../store.js';
import {renderHeader, params} from '../ui.js';

const user = await loadUser();
renderHeader();
const requested = params().get('next');
const safeNext = requested && /^(?:index|performance|seats|mypage|admin)\.html(?:\?[\w=&%-]*)?$/.test(requested)
    ? requested : 'mypage.html';
if (user) {
    // 이미 로그인한 사용자는 시연용 폼 없이 실제 사용자 페이지로 이동한다.
    location.replace(safeNext);
}
// 구글 로그인은 Spring Security가 /oauth2/authorization/google 에서 시작한다.
