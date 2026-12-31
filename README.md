# Wear OS WhatsApp Bridge

TL;DR: This module proxies the Wear OS WhatsApp linking call to another device running the actual primary installation of WhatsApp. Your watch stays paired to your daily-driver phone, even if that phone is only a linked WhatsApp device. Root required on both ends; Vector required on the source, optional on the target. Only a microG source has been tested—stock/GApps source devices are untested.

```text
Watch ↔ your daily-driver phone → bridge → primary WhatsApp device
         microG + root + Vector           root; Vector optional
```

**The bridge is needed for linking, not ordinary messaging in my tested setup.** Messages kept working after stopping it with both target methods.

## Backstory

You are resetting your main devices lots of times, switching them frequently, and are forced to use WhatsApp because everyone else does? Also want your chats backed up? Same here.

In my experience, repeated WhatsApp activations can land you in a cooldown. Why activate several times a day, you might ask? Because their local chat import function just sucks with my large backups—around 15–20 GB or more. Sometimes the backup isn't recognized during setup, and trying again means reactivating the app. Not claiming those are universal limits; that was my experience, and it got old fast.

This is overkill for many, but you can run your primary WhatsApp install on an Android emulator created through Android Studio (AVD). Then link your main phone and other devices as secondary devices. Keep the primary emulator active regularly so WhatsApp doesn't expire those linked sessions. For me, that gets the primary account out of the constant phone-reset cycle.

Now the situation gets trickier if you are daily-driving a Wear OS device (talking about myself). WhatsApp has a watch app where you can read chats, write replies, etc., and it can work independently from your phone. My watch is paired to my Android phone, which runs microG system-wide instead of a Google Apps ROM. My setup uses [my microG fork with Wear OS support](https://github.com/bioluks/GmsCore/releases). I update it as I find bugs, so use the releases page rather than a specific release linked here. The Wear OS work is awaiting testing and merging upstream: [microg/GmsCore#4113](https://github.com/microg/GmsCore/pull/4113). Don't assume an arbitrary upstream microG installation has the same support.

So what happens when you try to link watch WhatsApp? The secondary WhatsApp install on the phone tells you to initiate pairing from the primary device. That would mean pairing my watch to the emulator instead of my actual phone. Obviously a no-go, and expected nonsense from Meta's side as always.

What if we intercepted the request going to my linked phone and sent it to the emulator instead? Sounds cool. That's what I did.

One annoying issue: WhatsApp complained that the Wear OS APIs weren't available on the emulator. Installing and opening the official Wear OS app fixed it in my setup. You don't need to pair the watch to the emulator—it stays paired to your actual phone. I haven't independently traced exactly how WhatsApp detects API availability.

The source uses Vector hooks; a Frida-based source mode is not implemented. On the target, both the root helper (using Frida) and Vector worked for real linking. Root helper is the default because it doesn't need target Vector setup. If you already have Vector there, prefer it: it avoids deploying the root injector each session. Comparative stability and responsiveness haven't been measured, so no "ultimate stability" promises here.

This is how this app came to be. From the question: "Can I route/proxy the pairing call to my Android emulator?"

## Device requirements

- **Source (phone paired with the watch):** microG with Wear OS support, root, and Vector with this module scoped to Services. Source root-only mode is not supported. See the [Vector project](https://github.com/JingMatrix/Vector) for the hook framework.
- **Target (primary WhatsApp phone or emulator), both methods:** WhatsApp, Services with the Wearable API available, and the **Wear OS companion app installed and opened**. This resolved WhatsApp's API-discovery error in my setup. Do not move the watch's Wear OS pairing from the source.
- **Root helper target (default):** root, authorized classic ADB-over-TCP, and `xz` or Magisk BusyBox. Target Vector and a target bridge APK are not required.
- **Vector target:** root + Vector, with the bridge module scoped to Services and WhatsApp, and Target mode started in the bridge app.

## How to use

Build instructions are in [CONTRIBUTING.md](CONTRIBUTING.md). This is a pairing bridge, not a WhatsApp implementation or a chat proxy. It doesn't log pairing payloads or credentials, and it only runs when you manually start it.

1. **Prepare the source.** Install `app-debug.apk` on the phone paired with the watch. Enable its module in Vector for Services only. Restart scoped Services after installing or updating the module so its hooks load.
2. **Prepare the primary target.** Open WhatsApp and the Wear OS companion app there. Keep the primary WhatsApp account signed in.
3. **Choose a target method:**
   - **Root helper:** enable classic ADB-over-TCP on a trusted network. On the source bridge app, select Source and Root helper, then enter the target's ADB host and port. Approve the bridge app's own ADB key on the target when prompted. Wireless-debugging pairing-code ports aren't supported. No target bridge app is needed.
   - **Vector:** install the same current APK on the target and enable that module for Services and WhatsApp. Restart those scoped apps, then open the bridge app, select Target / Vector, and Start. On the source select Source / Vector and enter the target's classic ADB endpoint. Approve the source bridge's ADB key when prompted. Authentication is provisioned automatically through authorized ADB; no token copying is needed. Both devices need the updated app. Don't enable duplicate bridge modules on the target.
4. **Start the source bridge.** Confirm the source hook is connected and the target is ready before attempting watch linking. Root mode reports `Target: ready`; Vector mode should show the hook and source connected on the target. Recheck role and method selections if you reopen the screen.
5. **Link through WhatsApp's normal UI.** Open watch WhatsApp and follow the legitimate linking flow on the primary target. If the watch already has a working WhatsApp session, replacing it means logging out only that identified watch entry in the primary account's Linked devices. Leave other linked devices alone. **Do not factory-reset the watch, remove its Wear OS pairing, or clear account data.** If a request happened before the bridge was ready, reopen watch WhatsApp or use Retry.
6. **Stop when finished.** Check that linking completed and messages work, then Stop the source bridge and, for Vector mode, the target bridge too. Test a message after Stop. Both modes passed that test in my setup.

Only do this with devices and accounts you control. A fresh linking attempt can sacrifice your existing watch WhatsApp session; successful relinking isn't guaranteed on every setup. Don't expose ADB to the internet, and don't share session tokens or WhatsApp linking codes in issues.

## Verified status and limits

Real linking succeeded with a microG secondary phone paired to a Wear OS watch and a primary-account Android emulator. **Both target methods worked:** Vector, and root helper with the target bridge's Vector modules disabled. Each successful test recorded one forwarded request and response. Messages worked while the bridge was active and after stopping it; service/listener cleanup was also verified.

That's the tested topology, not universal compatibility. The target ARM64 injector is packaged but hasn't been device-tested. Source stock/GApps support and source root-only mode are not established. One `completion_failed NullPointerException` appeared during successful Vector linking and remains unexplained; details are in the development guide.

## Development

Clankers (LLMs) can start with [AGENTS.md](AGENTS.md). Humans are welcome there too—it covers architecture, security boundaries, testing, and debugging. [HANDOFF.md](HANDOFF.md) records verification details and known limitations.

See [SECURITY.md](SECURITY.md) before sharing diagnostics, and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for bundled-component licensing. Original bridge code is licensed under [Apache-2.0](LICENSE).
