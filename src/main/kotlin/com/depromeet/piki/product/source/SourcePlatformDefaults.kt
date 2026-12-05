package com.depromeet.piki.product.source

import java.net.URI
import java.net.URISyntaxException

// 표시명은 환경과 무관한 사실이라 저장소의 파일 하나로 두고, 백오피스 등록은 같은 도메인을 덮는 용도로만 남긴다(#1346)
object SourcePlatformDefaults {
    private const val RESOURCE = "/source-platforms.csv"
    private const val HOSTING = "hosting"

    val all: List<SourcePlatformDefault> by lazy {
        val resource = checkNotNull(javaClass.getResourceAsStream(RESOURCE)) { "$RESOURCE 가 없습니다." }
        parse(resource.bufferedReader(Charsets.UTF_8).use { it.readLines() })
    }

    internal fun parse(lines: List<String>): List<SourcePlatformDefault> {
        val defaults = lines.map { it.trim() }.filterNot { it.isEmpty() || it.startsWith("#") }.map(::parseLine)
        val duplicated = defaults.groupingBy { it.domain }.eachCount().filterValues { it > 1 }.keys
        require(duplicated.isEmpty()) { "같은 도메인이 두 번 적혔습니다: $duplicated" }
        return defaults
    }

    private fun parseLine(line: String): SourcePlatformDefault {
        val columns = line.split(',').map { it.trim() }
        require(columns.size in 2..3) { "형식은 도메인,표시명[,$HOSTING] 입니다: $line" }
        require(columns.size == 2 || columns[2] == HOSTING) { "셋째 칸은 $HOSTING 만 올 수 있습니다: $line" }
        val (domain, displayName) = columns
        // 어떤 URL host 와도 맞지 않는 줄(스킴·경로·공백·BOM)은 기동은 되는데 조용히 안 먹는다
        require(domain.contains('.') && domain == domain.trimEnd('.').lowercase() && domain == hostOf(domain)) {
            "도메인은 소문자 host 만 적습니다: $line"
        }
        require(displayName.isNotBlank()) { "표시명이 비었습니다: $line" }
        return SourcePlatformDefault(domain, displayName, hosting = columns.size == 3)
    }

    private fun hostOf(domain: String): String? =
        try {
            URI("https://$domain").host
        } catch (e: URISyntaxException) {
            null
        }
}

// 같은 도메인은 백오피스 등록이 이긴다. 표시명 결정과 백오피스 목록이 이 한 곳을 쓴다
fun List<SourcePlatformDefault>.notRegistered(registeredDomains: Set<String>): List<SourcePlatformDefault> = filterNot { it.domain in registeredDomains }

data class SourcePlatformDefault(
    val domain: String,
    val displayName: String,
    val hosting: Boolean,
)
