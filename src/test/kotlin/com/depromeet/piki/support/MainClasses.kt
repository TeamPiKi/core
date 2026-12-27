package com.depromeet.piki.support

import com.depromeet.piki.PikiApplication
import com.tngtech.archunit.core.domain.JavaClass
import org.springframework.modulith.core.ApplicationModules

/** 구조 검사 테스트가 함께 쓰는 운영 클래스 정보. 한 벌이 커서 테스트마다 따로 읽으면 테스트 JVM 의 힙이 모자란다. */
object MainClasses {
    const val BASE_PACKAGE = "com.depromeet.piki."

    val modules: ApplicationModules by lazy { ApplicationModules.of(PikiApplication::class.java) }

    val all: List<JavaClass> by lazy { modules.flatMap { it.basePackage } }

    /** 기본 패키지를 뺀 최상위 클래스 이름. */
    fun shortName(type: JavaClass): String = type.name.removePrefix(BASE_PACKAGE).substringBefore('$')
}
