// SPDX-License-Identifier: MIT
import QtQuick
import QtCore

Item {
    id: root
    property int displayed: -1
    property int generation: 0
    property url feedUrl: {
        const location = String(StandardPaths.writableLocation(StandardPaths.GenericCacheLocation))
        if (!location) return ""
        const base = location.startsWith("file:") ? location : "file://" + encodeURI(location)
        return base.replace(/\/$/, "") + "/codex-reserve/display.svg"
    }

    function refresh() {
        if (!String(feedUrl)) return
        if (loading) return
        const next = displayed === 0 ? 1 : 0
        const slot = images.itemAt(next)
        if (!slot) return
        loading = true
        generation += 1
        slot.source = String(feedUrl) + "?reading=" + generation
    }
    property bool loading: false
    Repeater {
        id: images
        model: 2
        Image {
            required property int index
            objectName: "codexReserveRingCache" + index
            anchors.fill: parent
            visible: root.displayed === index
            fillMode: Image.PreserveAspectFit
            cache: false
            asynchronous: true
            onStatusChanged: {
                if (status === Image.Ready) {
                    root.displayed = index
                    root.loading = false
                } else if (status === Image.Error) {
                    root.loading = false
                }
            }
        }
    }
    Timer {
        interval: 10000
        running: root.visible
        repeat: true
        triggeredOnStart: true
        onTriggered: root.refresh()
    }
    Component.onCompleted: Qt.callLater(refresh)
}
