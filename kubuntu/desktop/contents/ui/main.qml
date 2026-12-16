import QtQuick
import QtQuick.Layouts
import org.kde.plasma.plasmoid
import org.kde.plasma.core as PlasmaCore
import org.kde.plasma.plasma5support as Plasma5Support
import org.kde.kirigami as Kirigami

PlasmoidItem {
    id: root
    Plasmoid.backgroundHints: PlasmaCore.Types.NoBackground
    preferredRepresentation: fullRepresentation

    property var view: ({label: "—", fraction: 0, reverse: false, capturedAt: 0})
    property bool pending: false
    property bool stale: false
    property double repaintAt: 0
    property double lastNetworkCheck: 0
    readonly property string path: decodeURIComponent(Qt.resolvedUrl("../code/codex-reserve.py").toString().replace(/^file:\/\//, ""))
    readonly property string command: "/usr/bin/python3 '" + path.replace(/'/g, "'\\''") + "'"

    function poll() {
        if (pending) return
        const due = Date.now() - lastNetworkCheck >= 30000
        pending = true
        if (due) lastNetworkCheck = Date.now()
        runner.connectSource(command + (due ? "" : " --cache-only"))
    }

    Component.onCompleted: poll()

    Plasma5Support.DataSource {
        id: runner
        engine: "executable"
        connectedSources: []
        onNewData: (source, data) => {
            disconnectSource(source)
            root.pending = false
            try {
                const response = JSON.parse(data.stdout)
                if (typeof response.label !== "string" || response.label.length > 17
                    || typeof response.fraction !== "number" || !isFinite(response.fraction)
                    || response.fraction < 0 || response.fraction > 1
                    || typeof response.reverse !== "boolean")
                    throw new Error("Unexpected cache sample")
                if (response.capturedAt || !root.view.capturedAt)
                    root.view = response
                root.stale = !!response.stale || !response.capturedAt
                root.repaintAt = response.repaintAt || 0
            } catch (e) {
                root.stale = true
                root.repaintAt = 0
            }
            repaintClock.interval = Math.max(250, Math.min(30000, root.repaintAt - Date.now()))
            if (!root.repaintAt || root.repaintAt <= Date.now())
                repaintClock.interval = 30000
            repaintClock.restart()
        }
    }

    Timer {
        id: repaintClock
        interval: 30000
        repeat: true
        onTriggered: root.poll()
    }

    function resetRemaining(resetAt, now) {
        if (!Number.isFinite(resetAt)) return i18n("Unavailable")
        if (resetAt <= now) return i18n("Due; waiting for refreshed usage")
        let seconds = Math.max(1, Math.floor((resetAt - now) / 1000))
        const days = Math.floor(seconds / 86400)
        seconds %= 86400
        const hours = Math.floor(seconds / 3600)
        seconds %= 3600
        const minutes = Math.floor(seconds / 60)
        seconds %= 60
        const parts = []
        if (days > 0) parts.push(i18n("%1d", days))
        if (hours > 0) parts.push(i18n("%1h", hours))
        if (minutes > 0) parts.push(i18n("%1m", minutes))
        if (seconds > 0) parts.push(i18n("%1s", seconds))
        return parts.slice(0, 2).join(" ")
    }

    function tooltipText(now) {
        const details = view.details
        if (!details)
            return pending ? i18n("Checking usage…") : i18n("No usage reading available")
        const reserve = Number.isFinite(details.reserve)
            ? (details.reserve > 0 ? "+" : "") + details.reserve + "%"
            : i18n("Unavailable")
        const banked = Number.isInteger(details.bankedResets) && details.bankedResets >= 0
            ? String(details.bankedResets) : i18n("Unavailable")
        const lines = [
            i18n("Usage: %1% used", details.used),
            i18n("Reserve: %1", reserve),
            i18n("Weekly reset in: %1", resetRemaining(details.resetAt, now)),
            i18n("Banked resets: %1", banked)
        ]
        if (stale)
            lines.push(i18n("Last reading; live usage unavailable"))
        return lines.join("\n")
    }

    fullRepresentation: Item {
        id: gaugeView
        Layout.minimumWidth: 36
        Layout.minimumHeight: 45
        Layout.preferredWidth: 116
        Layout.preferredHeight: 138
        Accessible.name: i18n("Codex Reserve")
        Accessible.description: root.view.label

        Item {
            id: labelledGauge
            readonly property real labelHeight: title.implicitHeight + 2
            width: Math.max(0, Math.min(gaugeView.width, gaugeView.height - labelHeight))
            height: width + labelHeight
            anchors.centerIn: parent

            Image {
                objectName: "codexReserveSoftBackdrop"
                anchors.centerIn: parent
                width: parent.width * 1.44
                height: parent.height * 1.40
                fillMode: Image.Stretch
                source: "soft-backdrop.svg"
                sourceSize: Qt.size(Math.ceil(width * Screen.devicePixelRatio), Math.ceil(height * Screen.devicePixelRatio))
                smooth: true
            }

            Text {
                id: title
                width: parent.width
                text: "Codex"
                horizontalAlignment: Text.AlignHCenter
                font.pixelSize: Math.max(9, Math.min(18, Math.round(gaugeView.width * 0.15)))
                color: "#f8faff"
                style: Text.Outline
                styleColor: Qt.lighter(color, 1.15).hslLightness < .5 ? "#99ffffff" : "#aa17212d"
            }

            Gauge {
                id: ring
                anchors.top: title.bottom
                anchors.topMargin: 2
                anchors.horizontalCenter: parent.horizontalCenter
                width: parent.width
                height: width
                label: root.view.label
                fraction: root.view.fraction
                reverse: root.view.reverse
                textColor: "#f8faff"
            }
        }
        PlasmaCore.ToolTipArea {
            id: usageTooltip
            anchors.fill: parent
            mainText: "Codex"
            textFormat: Text.PlainText
            property double now: Date.now()
            subText: root.tooltipText(now)
            onContainsMouseChanged: if (containsMouse) now = Date.now()
            onAboutToShow: now = Date.now()
            Timer {
                interval: 1000
                running: usageTooltip.containsMouse
                repeat: true
                onTriggered: usageTooltip.now = Date.now()
            }
        }
    }
}
