package com.depromeet.piki.wishlist.service

import java.util.UUID

/** 위시 목록·상세가 우승 표시(#1236)를 위해 묻는 것. 우승을 기록하는 모듈이 구현한다. */
interface WishWinnerPort {
    /**
     * [itemIds] 중 이 사용자가 우승시킨 상품과 그 우승이 난 토너먼트들. 토너먼트는 최신 우승 순이고, 우승한 적 없는 상품은 맵에 없다.
     *
     * 한 상품이 여러 판에서 이길 수 있어 전부 돌려준다. 어느 것을 보여줄지는 화면이 정한다.
     */
    fun findWinnerTournamentIdsByItem(
        userId: UUID,
        itemIds: Collection<Long>,
    ): Map<Long, List<Long>>
}
