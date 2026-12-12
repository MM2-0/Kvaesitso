# Feed

## Built-in RSS news

1. Open **Settings → Gestures** and choose **Swipe left** or **Swipe right**.
2. Select **RSS news**, then swipe in that direction from the home screen.
3. Tap **Add feed** and paste a direct HTTPS link to an RSS or Atom feed.
   Use the gear to add more feeds or remove a subscription.

**All feeds** shows stories from every subscription, newest first. Tap a tab or swipe
between feeds. You can also scroll the tab row to find a source. Tap a story to open
it in your preferred app. Swipe back past **All feeds** or use Back to return home.

The page checks for updates when opened if its copy is at least 30 minutes old.
Pull down at the top of the list or tap the refresh icon to update the current source.
On **All feeds**, either action updates every source. If a source is unavailable, saved stories remain
visible while they are in the cache. Feed URLs are included in launcher settings backups.

## External feed providers

The feed content is provided by a third party app, which needs to be installed on the device.

### Google Discover

On most devices, the Google app is preinstalled as a feed provider. Unfortunately, the Google app
can't be embedded as a feed directly, because it only allows to be embedded by system apps and
development builds. If you want to use Google Discover as your feed provider, you can
install [AIDL Bridge](https://github.com/amirzaidi/AIDLBridge/releases)
as a workaround. AIDL Bridge acts as a bridge to allow third party apps to connect to the
Google Discover feed.

> [!WARNING]
> AIDL Bridge uses an unofficial workaround to expose the Google Discover feed to third party apps.
> This workaround might stop working without further notice. Use at your own risk.

### Other providers

The following feed providers have been tested and are known to be working:

- **[Neo-Feed](https://github.com/NeoApplications/Neo-Feed)**: A simple RSS feed reader
- **[Smartspacer](https://github.com/KieronQuinn/Smartspacer)**: A customizable widgets page

## Enable an external feed

After you have installed at least one feed provider, you can enable it under Settings >
Integrations > Feed. Then you can assign the feed action to the swipe right gesture under Settings >
Gestures

> [!NOTE]
> External providers use the **Feed** action, which is available for swipe right only.