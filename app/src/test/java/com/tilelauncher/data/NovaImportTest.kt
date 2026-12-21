package com.tilelauncher.data

import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class NovaImportTest {

    // Fixture synthétique : jamais la vraie sauvegarde, qui liste les applis de l'utilisateur.
    private fun layout(items: String, subgrid: Boolean = true) = """
        {"kind": "home", "version": 1, "columns": 6, "rows": 7, "subgrid": $subgrid, "items": [$items]}
    """

    private fun app(x: Int, y: Int, component: String, kind: String = "desktop", page: Int = 0, profile: String = "personal") = """
        {"placement": {"kind": "$kind", "page": $page, "x": $x, "y": $y},
         "content": {"kind": "app", "app": {"component": "$component", "profile": "$profile"}}}
    """

    @Test
    fun subgridCoordinatesAreHalved() {
        assertEquals(
            listOf(NovaItem.App("com.example.a/.Main", col = 2, row = 3)),
            NovaImport.parse(layout(app(4, 6, "com.example.a/.Main"))),
        )
    }

    @Test
    fun coordinatesAreKeptWithoutSubgrid() {
        assertEquals(
            listOf(NovaItem.App("com.example.a/.Main", col = 4, row = 6)),
            NovaImport.parse(layout(app(4, 6, "com.example.a/.Main"), subgrid = false)),
        )
    }

    @Test
    fun laterPagesAreStackedBelow() {
        assertEquals(
            listOf(NovaItem.App("com.example.a/.Main", col = 1, row = 7 + 2)),
            NovaImport.parse(layout(app(2, 4, "com.example.a/.Main", page = 1))),
        )
    }

    @Test
    fun itemsComeOutInReadingOrder() {
        val items = listOf(app(2, 2, "com.example.c/.Main"), app(4, 0, "com.example.b/.Main"), app(0, 0, "com.example.a/.Main"))
        assertEquals(
            listOf("com.example.a/.Main", "com.example.b/.Main", "com.example.c/.Main"),
            NovaImport.parse(layout(items.joinToString(","))).map { (it as NovaItem.App).component },
        )
    }

    @Test
    fun dockIsIgnored() {
        val items = app(0, 0, "com.example.a/.Main") + "," + """
            {"placement": {"kind": "dock", "column": 0},
             "content": {"kind": "app", "app": {"component": "com.example.b/.Main", "profile": "personal"}}}
        """
        assertEquals(
            listOf(NovaItem.App("com.example.a/.Main", col = 0, row = 0)),
            NovaImport.parse(layout(items)),
        )
    }

    @Test
    fun folderKeepsTitleAndChildrenInOrder() {
        val folder = { title: String -> """
            {"placement": {"kind": "desktop", "page": 0, "x": 2, "y": 0},
             "content": {"kind": "folder", $title "apps": [
               {"component": "com.example.b/.Main", "profile": "personal"},
               {"component": "com.example.a/.Main", "profile": "personal"}]}}
        """ }
        val children = listOf(NovaItem.App("com.example.b/.Main"), NovaItem.App("com.example.a/.Main"))
        assertEquals(
            listOf(NovaItem.Folder("jeux", col = 1, row = 0, apps = children)),
            NovaImport.parse(layout(folder("\"title\": \"jeux\","))),
        )
        assertEquals(
            listOf(NovaItem.Folder(null, col = 1, row = 0, apps = children)),
            NovaImport.parse(layout(folder(""))),
        )
        assertEquals(
            listOf(NovaItem.Folder(null, col = 1, row = 0, apps = children)),
            NovaImport.parse(layout(folder("\"title\": null,"))),
        )
        assertEquals(
            listOf(NovaItem.Folder(null, col = 1, row = 0, apps = children)),
            NovaImport.parse(layout(folder("\"title\": \" \","))),
        )
    }

    @Test
    fun otherProfilesAndUnknownKindsAreIgnored() {
        val items = listOf(
            app(0, 0, "com.example.a/.Main"),
            app(2, 0, "com.example.b/.Main", profile = "work"),
            """{"placement": {"kind": "desktop", "page": 0, "x": 4, "y": 0}, "content": {"kind": "widget", "provider": "com.example.c/.W"}}""",
        ).joinToString(",")
        assertEquals(
            listOf(NovaItem.App("com.example.a/.Main", col = 0, row = 0)),
            NovaImport.parse(layout(items)),
        )
    }

    @Test
    fun otherFormatsAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            NovaImport.parse("""{"kind": "drawer", "items": []}""")
        }
        assertThrows(JSONException::class.java) {
            NovaImport.parse("""{"kind": "home"}""")
        }
        // Une sauvegarde tile-launcher est un objet sans « kind ».
        assertThrows(IllegalArgumentException::class.java) {
            NovaImport.parse("""{"format": 1, "tiles": []}""")
        }
    }

    @Test
    fun outOfGridCoordinatesAreIgnored() {
        val items = listOf(
            app(-2, 0, "com.example.a/.Main"),
            app(0, -2, "com.example.b/.Main"),
            app(0, 0, "com.example.c/.Main", page = -1),
            app(0, 0, "com.example.d/.Main", page = Int.MAX_VALUE),
            app(0, 0, "com.example.e/.Main"),
        ).joinToString(",")
        assertEquals(
            listOf(NovaItem.App("com.example.e/.Main", col = 0, row = 0)),
            NovaImport.parse(layout(items)),
        )
    }

    private fun dockApp(column: Int, component: String, profile: String = "personal") = """
        {"placement": {"kind": "dock", "column": $column},
         "content": {"kind": "app", "app": {"component": "$component", "profile": "$profile"}}}
    """

    @Test
    fun dockKeepsPersonalAppsByColumn() {
        val items = listOf(
            dockApp(2, "com.example.c/.Main"),
            dockApp(0, "com.example.a/.Main"),
            dockApp(1, "com.example.work/.Main", profile = "work"),
            dockApp(6, "com.example.far/.Main"),
            dockApp(-1, "com.example.neg/.Main"),
            app(0, 0, "com.example.desk/.Main"),
            """{"placement": {"kind": "dock", "column": 3}, "content": {"kind": "folder", "apps": []}}""",
        )
        assertEquals(
            listOf("com.example.a/.Main", null, "com.example.c/.Main", null, null, null),
            NovaImport.parseDock(layout(items.joinToString(","))),
        )
    }
}
