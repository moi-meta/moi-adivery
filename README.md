# moi-adivery

Inline and bottom-docked Adivery banners for Android with lifecycle handling and explicit retries.

**0.6.0** for moi 2.3.0 · [API reference](https://moi-meta.github.io/moi/v2.3.0/#moi-adivery@0.6.0) · [Registry](https://moi-meta.github.io/moi-registry/?package=moi-adivery@0.6.0) · [For moi 1.1](https://github.com/moi-meta/moi-adivery/tree/v0.4.0)

Standard 320 × 50 dp Adivery banners for Android apps built with [moi 2.3.0](https://github.com/moi-meta/moi/tree/v2.3.0). This community adapter supports ARM64 and x86_64. It works independently of any store or billing library.

The [sample app](example/main.moi) on `main` uses [moi 2.3.0 syntax](https://github.com/moi-meta/moi/blob/v2.3.0/docs/language.md). For older SDKs, use the matching package tag.

The [editor metadata](moi-editor.json) ships with this version. Run `moi deps .` in your project to load it in VS Code and Zed.

## R8 and SDK compatibility

The Android SDK 4.10.0 consumer rules omit two optional MBridge mediation types. This package declares those exact types in `native.android.optionalClasses` for standard Adivery banners. It does not install MBridge or disable other R8 checks. Recheck the exceptions when upgrading the vendor SDK.

When upgrading moi, update this pin before the first optimized build.

## Install

Copy the [example](example/) to a writable project directory. It declares an Android flavor named `myket`. Set `MOI_PUBLIC_ADIVERY_APP_ID` and `MOI_PUBLIC_ADIVERY_BANNER_ID` in your environment to the application ID and standard banner placement ID from the same Adivery profile. For development, use the [vendor's demo profile](https://github.com/adivery/adivery-android-sample/blob/master/app/src/main/java/com/adivery/sample/AdProfile.kt). Keep production identifiers out of source control. Both values are public in an APK.

```sh
moi add moi-adivery@0.6.0 --flavor myket
moi build . --flavor myket --target arm64-v8a --release --write-lock
# Review the resolved dependencies and SHA-256 values.
moi build . --flavor myket --target arm64-v8a --release --offline
```

Repeat for `x86_64`. Commit both Maven locks to your app. [Sign the APK](https://github.com/moi-meta/moi/blob/v2.3.0/docs/distribution.md#signing) for installation. The public setting `adiveryAppId` becomes Android metadata named `org.moi.adivery.APP_ID`. The app passes the `banner` setting as the placement. Never substitute one ID for the other.

## Render a banner

```scheme
(import
  moi/build
  moi/view
  moi-adivery:ads)

(defview screen [state]
  (view/stack :screen :center :center
    (view/label :title "Hello")
    (ads/dock :footer (build/setting "banner") #f)))
```

Use one `ads/dock` at the root for a bottom strip. The host reserves space after loading. For inline placement, `(ads/banner :footer placement #f)` returns a sized native view. The parent owns the space. Both accept a stable key, placement string and either `#f` or `(ads/retry serial)`. Increase the positive integer on each explicit retry. The example uses a button. Repainting an unchanged view never requests an ad.

Handle `(native-view key kind data width height)` in your reducer. String kinds include `loaded`, `hidden`, `impression`, `clicked`, `error` and the host's `size`. Errors contain a short reason. Clear inline space on hidden or error. Keep the loading view mounted. To stop requests, remove the element entirely.

In a shared desktop app with release-only Android packages, list `moi-adivery` in the flavor's `plugins` and use `view/native-view` with provider `"moi-adivery"` and JSON settings `{"unit":"placement-id","serial":0}`. This keeps Android imports out of other builds.

## Lifecycle and privacy

Resolve entitlement and consent before mounting. The first resumed mount configures [Adivery](https://github.com/adivery/adivery-android-sample) once per process. Pause detaches the banner. Resume requests a fresh one. Removal disables callbacks. Do not automate ad clicks or use production placements for tests.

The [manifest](moi-package.json) pins [com.adivery:sdk:4.10.0](https://central.sonatype.com/artifact/com.adivery/sdk/4.10.0). Review network access, advertising ID, package visibility, crash reporting and other merged components against your store disclosures. This wrapper uses the MIT license. The vendor SDK and transitive dependencies retain their own terms.

## Public API

Select a call for its parameters, return value, examples and source. For local help use `moi api list moi-adivery`.

### `moi-adivery`

`(import moi-adivery:adivery)`

| Call | Purpose |
| --- | --- |
| [`(adivery/banner key placement action)`](https://moi-meta.github.io/moi/v2.3.0/#moi-adivery@0.6.0/banner) | Place a 320 × 50 dp Adivery banner inline on Android. Pass a stable key, a banner placement ID and #f or a numbered retry. Configure adiveryAppId separately. |
| [`(adivery/dock key placement action)`](https://moi-meta.github.io/moi/v2.3.0/#moi-adivery@0.6.0/dock) | Mount a single Adivery banner at the bottom of the root stack. Pass the placement ID and #f or a retry. Resolve consent and entitlement before mounting. |
| [`(adivery/retry serial)`](https://moi-meta.github.io/moi/v2.3.0/#moi-adivery@0.6.0/retry) | Request a fresh banner after a failure. Increase the positive integer on each explicit retry. |

## Rewarded video

`(ads/rewarded :video placement serial :prepare page)` attaches a service to an existing page. Use the same Android app ID as banners and a dedicated rewarded placement. Switch to `:show` with that serial on an explicit action, or start with `:show` to prepare and present. To cancel, supply `:cancel` and the same serial. Only one placement can present at a time. Use positive increasing IDs and wait for a terminal reply before the next request.

Handle `(native-service video kind id)` with string payloads. `"prepared"` is informational. `"earned"`, `"skipped"`, `"failed"`, `"cancelled"` and `"timeout"` are terminal. Check the ID and eligibility before granting anything. The preparation deadline is 18 seconds and presentation has 180 seconds. Cancellation stops callbacks and cannot dismiss a vendor-owned window. Removing the owner closes the channel without a reply. Include this package only in the selected ad flavor.
