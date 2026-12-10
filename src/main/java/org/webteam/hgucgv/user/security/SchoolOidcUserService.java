
package org.webteam.hgucgv.user.security;

import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;
import org.webteam.hgucgv.user.service.UserService;

import java.util.Locale;

@Service
public class SchoolOidcUserService extends OidcUserService {

    private final UserService userService;

    public SchoolOidcUserService(UserService userService) {
        this.userService = userService;
    }

    @Override
    /*
    구글에서 받은 데이터는 token 형태로 받는데 OidcUserRequest에 담긴다.
     */
    public OidcUser loadUser(OidcUserRequest userRequest)
            throws OAuth2AuthenticationException {

        // 1. Google 사용자 정보가 OidcUser에 담겨 반환된다.
        OidcUser oidcUser = super.loadUser(userRequest);
        // 2. 이메일 및 이메일 인증 여부 확인
        String email = oidcUser.getEmail();
        Boolean emailVerified = oidcUser.getEmailVerified();

        if (!Boolean.TRUE.equals(emailVerified)) {
            throw new OAuth2AuthenticationException(
                    new OAuth2Error("email_not_verified"),
                    "인증되지 않은 이메일입니다."
            );
        }

        if (email == null || email.isBlank()) {
            throw new OAuth2AuthenticationException(
                    new OAuth2Error("email_missing"),
                    "이메일 정보를 찾을 수 없습니다."
            );
        }

        // 3. 학교 이메일 검증
        String normalizedEmail = email.toLowerCase(Locale.ROOT);

        boolean isSchoolEmail =
                normalizedEmail.endsWith("@handong.ac.kr")
                        || normalizedEmail.endsWith("@handong.edu");

        if (!isSchoolEmail) {
            throw new OAuth2AuthenticationException(
                    new OAuth2Error("invalid_school_email"),
                    "한동대학교 이메일로만 로그인할 수 있습니다."
            );
        }

        // 4. Google 사용자 정보 추출
        String googleSub = oidcUser.getSubject();
        String name = oidcUser.getFullName();
        // 이름이 없을 경우 @ 전까지 이메일로 이름을 정함
        if (name == null || name.isBlank()) {
            name = normalizedEmail.substring(
                    0, normalizedEmail.indexOf("@")
            );
        }

        if (name.length() > 50) {
            name = name.substring(0, 50);
        }

        // 5. DB 사용자 등록 또는 기존 사용자 조회
        userService.registerIfAbsent(
                googleSub,
                normalizedEmail,
                name
        );

        // 6. 검증을 통과한 OIDC 사용자 반환
        /*
         해당 메서드는 spring security가 실행 -> spring security로 반환
         Spring Security는 반환받은 OidcUser를 로그인한 사용자의 신원 정보인 Principal로 사용
         -> AuthController 에서 @AuthenticationPrincipal로 OidcUser를 받을 수 있음
         */

        return oidcUser;
    }
}
