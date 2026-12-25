package com.depromeet.piki.admin.extraction

import com.depromeet.piki.admin.access.AdminSession
import com.depromeet.piki.admin.config.ClientIp
import com.depromeet.piki.common.config.ConditionalOnAdminEnabled
import com.depromeet.piki.product.routing.DomainAccess
import io.swagger.v3.oas.annotations.Hidden
import jakarta.servlet.http.HttpServletRequest
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam

// 도메인 접근 정책 관리 화면(#9 디스패처). 갈래별 보드(목록·필터)와 상세(수정·삭제) 두 화면의 SSR —
// AdminTemplateController 의 목록 → 편집 진입과 같은 토대 (게이트는 슬랙-세션 #526,
// actor 폴백은 AdminSession.actorName(request)).
// 파괴적 액션(삭제)은 보드에 두지 않는다. 상세로 들어와 도메인·정책·사유를 확인한 뒤 실행한다 —
// 목록 인라인 삭제 + confirm() 은 오클릭이 곧 즉시 적용(차단 해제)이라 되돌릴 창이 없었다.
@Hidden
@Controller
@ConditionalOnAdminEnabled
@RequestMapping("/admin/extraction-policies")
class AdminExtractionPolicyController(
    private val adminExtractionPolicyService: AdminExtractionPolicyService,
) {
    // guide: 상세 화면이 "정책 종류 설명" 링크로 보낼 때 그 설명을 펼친 채 연다.
    @GetMapping
    fun board(
        @RequestParam(required = false) access: String?,
        @RequestParam(required = false) guide: String?,
        model: Model,
    ): String = boardView(access, model, guideOpen = !guide.isNullOrBlank())

    // 추가 폼은 허락 근거를 받지 않는다(save 의 기본값 = null). 허락은 "메일로 받아 원장에 남기는" 조작이라
    // 근거 입력·현재 상태 확인이 있는 상세 화면의 몫이다 — 목록의 한 줄짜리 폼에서 지나가듯 켤 일이 아니다.
    // 그래서 여기서 ALLOWED 를 고르면 근거 필수 가드에 걸려 "상세에서 근거를 남겨라"는 안내가 뜬다.
    @PostMapping
    fun add(
        @RequestParam domain: String,
        @RequestParam access: DomainAccess,
        @RequestParam(required = false) reason: String?,
        request: HttpServletRequest,
        model: Model,
    ): String =
        try {
            adminExtractionPolicyService.save(domain, access, reason, actor = AdminSession.actorName(request), clientIp = ClientIp.of(request))
            "redirect:/admin/extraction-policies?updated"
        } catch (e: IllegalArgumentException) {
            // 정규화·길이 검증 실패 — 제출값(access 선택 포함)을 유지한 채 보드 화면에 에러를 표시한다(400 JSON 대신 SSR).
            model.addAttribute("error", e.message)
            model.addAttribute("draftDomain", domain)
            model.addAttribute("draftReason", reason)
            boardView(filter = null, model = model, selectedAccess = access.name)
        }

    @GetMapping("/{domain}")
    fun detail(
        @PathVariable domain: String,
        model: Model,
    ): String =
        try {
            detailView(adminExtractionPolicyService.find(domain), model)
        } catch (e: IllegalArgumentException) {
            // 다른 운영자가 방금 지웠거나 URL 을 손으로 친 경우 — 띄울 대상이 없으므로 보드로 돌린다.
            "redirect:/admin/extraction-policies?missing"
        }

    // 상세의 정책·사유·허락 근거 수정. save 가 upsert 라 추가 폼과 같은 경로를 탄다 (도메인은 PK 라 상세에서
    // 바꾸지 않는다). 셋을 한 폼으로 받는 이유: 정책이 바뀌는 순간이 곧 근거가 새로 필요한 순간이라, 따로
    // 저장되면 "403 봇 차단" 사유가 ALLOWED 행에 남는 식으로 근거가 정책과 어긋난다.
    @PostMapping("/{domain}")
    fun update(
        @PathVariable domain: String,
        @RequestParam access: DomainAccess,
        @RequestParam(required = false) reason: String?,
        @RequestParam(required = false) permissionRef: String?,
        request: HttpServletRequest,
        model: Model,
    ): String =
        try {
            adminExtractionPolicyService.save(
                domain,
                access,
                reason,
                actor = AdminSession.actorName(request),
                clientIp = ClientIp.of(request),
                permissionRef = permissionRef,
            )
            "redirect:/admin/extraction-policies?updated"
        } catch (e: IllegalArgumentException) {
            // find 가 다시 던질 수 있다 — 그 사이 다른 운영자가 행을 지웠거나, 애초에 domain 이 정규화를 통과 못 하는
            // 값(경로에 공백 등)이라 save 가 막힌 경우다. 복구 경로에서 새 예외가 새면 GlobalExceptionHandler 가
            // 화면을 raw JSON 400 으로 갈아치워, 에러 메시지도 제출값도 함께 잃는다(#988). 그 땐 목록으로 돌린다.
            runCatching { adminExtractionPolicyService.find(domain) }
                .map { policy ->
                    model.addAttribute("error", e.message)
                    model.addAttribute("draftReason", reason)
                    detailView(policy, model, selectedAccess = access.name, draftPermissionRef = permissionRef)
                }.getOrElse { "redirect:/admin/extraction-policies?missing" }
        }

    @PostMapping("/{domain}/delete")
    fun delete(
        @PathVariable domain: String,
        request: HttpServletRequest,
        model: Model,
    ): String =
        try {
            adminExtractionPolicyService.delete(domain, actor = AdminSession.actorName(request), clientIp = ClientIp.of(request))
            "redirect:/admin/extraction-policies?deleted"
        } catch (e: IllegalArgumentException) {
            model.addAttribute("error", e.message)
            boardView(filter = null, model = model)
        }

    // 보드 화면의 모델 채우기 단일 지점 — 정상 목록과 두 에러 재표시 경로가 공유한다
    // (한쪽만 갱신돼 에러 화면에서 모델이 비는 함정 방지).
    // selectedAccess 기본값이 BLOCKED 인 이유: 값이 둘뿐이라 "아무것도 안 바꾸는 값"이 없다. ALLOWED 를 기본에
    // 두면 도메인만 치고 엔터한 오조작이 허락으로 저장될 수 있으므로, 되돌리기 쉬운 쪽(행 삭제 = 즉시 등록 재개)을
    // 기본에 둔다. ALLOWED 는 근거 필수 가드가 한 번 더 막아 어느 쪽으로도 지나가듯 켜지지 않는다.
    // guideOpen 은 모델로 넘긴다. 템플릿의 th:attr 안에서는 요청 파라미터(param) 접근이 막혀 있다.
    private fun boardView(
        filter: String?,
        model: Model,
        selectedAccess: String? = null,
        guideOpen: Boolean = false,
    ): String {
        model.addAttribute("board", adminExtractionPolicyService.board(parseAccess(filter)))
        model.addAttribute("accesses", DomainAccess.entries)
        model.addAttribute("selectedAccess", selectedAccess ?: DomainAccess.BLOCKED.name)
        model.addAttribute("guideOpen", guideOpen)
        return "admin/extraction-policies"
    }

    // knownAccess: 저장된 access 문자열이 이 바이너리의 enum 에 있는가. 없으면(신버전이 만든 값 → 구버전 롤백)
    // select 에 고를 항목이 없으므로 화면이 경고를 띄우고 운영자가 알려진 정책으로 교체하거나 삭제하게 한다.
    //
    // 허락 근거도 selectedAccess 와 같은 방식으로 컨트롤러가 확정해 넘긴다 — 에러 재표시에서는 방금 제출한
    // 값을, 평소에는 저장된 값을 보여준다.
    private fun detailView(
        policy: ExtractionPolicyView,
        model: Model,
        selectedAccess: String? = null,
        draftPermissionRef: String? = null,
    ): String {
        model.addAttribute("policy", policy)
        model.addAttribute("accesses", DomainAccess.entries)
        model.addAttribute("selectedAccess", selectedAccess ?: policy.access)
        model.addAttribute("knownAccess", DomainAccess.entries.any { it.name == policy.access })
        model.addAttribute("permissionRefValue", draftPermissionRef ?: policy.permissionRef)
        return "admin/extraction-policy-detail"
    }

    // ?access= 는 tolerant 하게 읽는다 — 모르는 값이면 400 대신 "필터 없음(전체)"으로 떨군다. 옛 링크를 눌렀거나
    // URL 을 손으로 고쳤을 때 화면이 깨지는 것보다, 전체 보드를 보여주는 편이 백오피스에서 덜 위험하다.
    private fun parseAccess(raw: String?): DomainAccess? = DomainAccess.entries.find { it.name == raw }
}
