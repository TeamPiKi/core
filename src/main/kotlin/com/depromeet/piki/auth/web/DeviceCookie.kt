package com.depromeet.piki.auth.web

// 기기 식별자를 담는 쿠키(#922). 서버가 심지 않고 클라이언트가 FCM 토큰 등록 시점에 직접 심는다.
// 그래서 서버가 심는 토큰 쿠키(TokenCookieWriter)와 섞지 않는다.
object DeviceCookie {
    const val DEVICE_ID = "device_id"
}
