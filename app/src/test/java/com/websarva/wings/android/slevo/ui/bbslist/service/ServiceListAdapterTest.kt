package com.websarva.wings.android.slevo.ui.bbslist.service

import org.junit.Assert.assertEquals
import org.junit.Test
import slevo.service.ServiceListItem

/** 既存のサービス表示情報を、共有サービス一覧の表示項目へ変換する処理を確認する。 */
class ServiceListAdapterTest {
    @Test
    fun convertsServiceInfo() {
        val source = ServiceInfo(
            serviceId = 9,
            domain = "5ch.io",
            name = "5ch.io",
            menuUrl = "https://menu.5ch.io/bbsmenu.html",
            boardCount = 1072,
        )

        assertEquals(ServiceListItem(key = "9", name = "5ch.io", boardCount = 1072), source.toServiceListItem())
    }
}
