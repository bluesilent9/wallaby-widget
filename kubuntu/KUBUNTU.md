# Codex Reserve for Kubuntu

Unpack the Kubuntu release and run `./install.sh` as your usual user; do not
use sudo. Add **Codex Reserve** through Plasma’s **Add Widgets** menu.
Plasma Edit Mode moves and resizes the transparent desktop ring. The signed-in
Codex installation on this computer supplies usage; nothing is fetched from
your Android widget and no reset is ever redeemed by the widget.

Optional: in **System Settings → Screen Locking → Appearance**, choose
**Wallaby Widget (photo + ring + label)**. The installer carries across a static
lock-screen photo if Plasma has one saved as its Image wallpaper.
Otherwise use **Choose photo** to pick the same file (or another one).
Drag the ring in the preview, size it if desired, then click **Apply**.
The desktop wallpaper and unlock controls are not changed.

The lock screen only reads the last locally cached drawing. It does not start
Codex, listen on a port, read credentials or contact a server. While Kubuntu
is awake it checks for a fresh drawing every ten seconds; the desktop widget
or optional user timer supplies new readings. Use
`./install.sh --enable-background` if you want updates when the Plasma
widget is not on your desktop. If the machine is asleep, the display holds
its previous reading until a new one is available after wake. If there has
never been a reading the lock screen shows the photo without the ring.
Anyone who can see the lock screen can see the ring once you opt in.
To stop the optional refresher, run `systemctl --user disable --now codex-reserve.timer`.

The number in the ring is **+N** when N earned Codex resets are confirmed.
In this case the ring shows current usage, clockwise. With no confirmed
banked reset the usual reserve, used-percentage and countdown displays apply.
No Dot balance, Anthropic usage, other provider or paid credit balance is used.

## Computer label (Kubuntu only)

Add **Wallaby Widget — Computer Label** from Plasma's Add Widgets picker and
drag it into the bottom-right corner of your desktop. Right-click it and choose
**Edit computer label…** to set the gold line. This is a single per-user setting;
the lock screen reads the same text the next time it opens. Leave it blank to
hide the second line. The installer reads the computer's hostname and adds
`.local` for a short hostname. The running desktop label also refreshes the hostname for both surfaces.
The wallpaper plugin automatically positions the label in the lower-right
corner. Use an unlabelled photo to avoid seeing two labels.
