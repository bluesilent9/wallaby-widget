import QtQuick

Item {
    id: gauge
    property string label: "—"
    property real fraction: 0
    property bool reverse: false
    property color textColor: "white"

    Canvas {
        id: ring
        anchors.fill: parent
        onWidthChanged: requestPaint()
        onHeightChanged: requestPaint()

        function colour(t) {
            const colours = [[57,232,139], [255,209,102], [255,80,92]]
            const band = Math.min(1, Math.floor(t * 2))
            const p = t * 2 - band
            return Qt.rgba((colours[band][0] + (colours[band+1][0]-colours[band][0])*p)/255,
                           (colours[band][1] + (colours[band+1][1]-colours[band][1])*p)/255,
                           (colours[band][2] + (colours[band+1][2]-colours[band][2])*p)/255, 1)
        }

        onPaint: {
            let ctx = getContext("2d")
            ctx.clearRect(0,0,width,height)
            const span = Math.min(width, height)
            if (!span) return
            const x = width / 2, y = height / 2, rad = span * 134/312
            function track(w, colour) {
                ctx.beginPath(); ctx.arc(x, y, rad, 0, Math.PI * 2)
                ctx.lineWidth = w * span / 312
                ctx.strokeStyle = colour; ctx.stroke()
            }
            track(18, Qt.rgba(23/255,33/255,45/255,.49))
            track(9, Qt.rgba(244/255,248/255,1,.42))
            const f = Math.max(0, Math.min(1, gauge.fraction))
            if (f <= 0) return
            const n = Math.max(1, Math.ceil(f * 180))
            const dir = gauge.reverse ? -1 : 1
            const origin = -Math.PI / 2
            function angle(t) { return origin + Math.PI * 2 * dir * t }
            function shade(t) { return colour(gauge.reverse ? 1-t : t) }
            ctx.lineWidth = 15 * span / 312
            ctx.lineCap = "butt"
            for (let i=0; i<n; ++i) {
                const from = i / n * f, to = Math.min(f, (i + 1.08) / n * f)
                ctx.strokeStyle = shade((from + to) / 2)
                ctx.beginPath(); ctx.arc(x, y, rad, angle(from), angle(to), gauge.reverse); ctx.stroke()
            }
            if (f < 1) {
                for (const end of [0, f]) {
                    const a = angle(end)
                    ctx.beginPath()
                    ctx.fillStyle = shade(end)
                    ctx.arc(x + rad * Math.cos(a), y + rad * Math.sin(a), 7.5 * span/312, 0, Math.PI*2)
                    ctx.fill()
                }
            }
        }
    }

    onFractionChanged: ring.requestPaint()
    onReverseChanged: ring.requestPaint()

    Text {
        anchors.centerIn: parent
        width: parent.width * .72
        horizontalAlignment: Text.AlignHCenter
        font.bold: true
        font.pixelSize: Math.max(9, Math.round(parent.width * .245))
        fontSizeMode: Text.Fit
        minimumPixelSize: 6
        color: gauge.textColor
        style: Text.Outline
        styleColor: Qt.lighter(gauge.textColor, 1.15).hslLightness < .5 ? "#99ffffff" : "#aa17212d"
        text: gauge.label
    }
}
