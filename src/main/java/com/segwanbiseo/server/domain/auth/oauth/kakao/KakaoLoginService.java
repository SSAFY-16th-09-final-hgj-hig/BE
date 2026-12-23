package com.segwanbiseo.server.domain.auth.oauth.kakao;

import com.segwanbiseo.server.domain.auth.service.AuthService;
import com.segwanbiseo.server.domain.auth.service.AuthTokens;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class KakaoLoginService {  // 카카오 응답을 기다리는 동안 DB 커넥션을 잡지 않도록 @Transactional 제외

    private final KakaoClient kakaoClient;
    private final AuthService authService;

    public AuthTokens login(String code) {
        KakaoUser user = kakaoClient.fetchUser(code);

        try {
            return authService.loginWithKakao(user.id(), user.nickname());
        }
        catch (DataIntegrityViolationException e) {  // 동시에 첫 로그인에서 다른 요청이 먼저 가입되면 그 회원으로 로그인
            return authService.loginWithKakao(user.id(), user.nickname());
        }
    }

    public AuthTokens cancelWithdrawal(String code) {
        return authService.cancelWithdrawalWithKakao(kakaoClient.fetchUser(code).id());
    }

}
