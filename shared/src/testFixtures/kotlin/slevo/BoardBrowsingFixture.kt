package slevo

/** Android版と共有コードに同じ合成レスポンスと期待値を渡す。 */
internal object BoardBrowsingFixture {
    const val MENU_URL = "https://menu.example.org/bbsmenu.html"
    const val BOARD_URL = "https://a.5ch.net/demo/"
    const val SUBJECT_URL = "${BOARD_URL}subject.txt"
    const val ETAG = "\"board-v1\""
    const val MODIFIED = "Tue, 14 Nov 2023 22:13:20 GMT"

    val html = """
        <head><base href="https://menu.example.org/"></head>
        <font>
        <a href="https://example.org/">案内</a>
        <b>雑談</b><br>
        <a href="https://a.5ch.net/demo/">質問 &amp; 雑談</a><br>
        <a href="/other/">別の板</a>
        <b>空のカテゴリ</b>
        <b>ニュース</b><a href="https://b.5ch.io/news/">速報</a>
        </font>
    """.trimIndent()

    val htmlCategories = listOf(
        "雑談" to listOf("質問 & 雑談" to BOARD_URL, "別の板" to "https://menu.example.org/other/"),
        "空のカテゴリ" to emptyList(),
        "ニュース" to listOf("速報" to "https://b.5ch.io/news/"),
    )

    val json = """
        {"menu_list":[
            {"category_name":"ニュース","category_content":[
                {"board_name":"速報","url":"https://b.5ch.io/news/"},
                {"board_name":"地域","url":"https://b.5ch.io/local/"}
            ]},
            {"category_name":"雑談","category_content":[]}
        ]}
    """.trimIndent()

    val jsonCategories = listOf(
        "ニュース" to listOf("速報" to "https://b.5ch.io/news/", "地域" to "https://b.5ch.io/local/"),
        "雑談" to emptyList(),
    )

    val subject = listOf(
        "1700000002.dat<>質問 (再掲) &amp; 回答 (23)",
        "invalid.dat<>不正な行 (4)",
        "1700000001.dat<>長音・かな &#128512; (1)",
        "",
    ).joinToString("\r\n")

    val threads = listOf(
        Triple("質問 (再掲) & 回答", 23, "https://a.5ch.net/demo/dat/1700000002.dat"),
        Triple("長音・かな 😀", 1, "https://a.5ch.net/demo/dat/1700000001.dat"),
    )
}
