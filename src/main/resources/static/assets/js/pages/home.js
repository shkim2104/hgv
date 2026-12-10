import {
    renderHeader,
    renderFooter
} from '../ui.js';

// 메인 페이지에서는 공연 목록을
// JavaScript로 생성하지 않는다.
//
// 공연 목록은 Thymeleaf가 서버에서 렌더링한다.

renderHeader('home');
renderFooter();