(import (chezscheme) (moi test) (prefix (moi json) json:) (prefix (moi-adivery) provider/))

(test "moi-adivery provider commands"
  (let ([owner (provider/banner 'sample "placement" #f)])
    (expect (provider/rewarded 'movie "unit" 1 'prepare owner))
    (expect-raises condition? (provider/rewarded 'movie "unit" 0 'show owner))
    (expect-raises condition? (provider/rewarded 'movie "unit" 1 'earn owner)))
  (expect (provider/banner 'sample "placement" #f))
  (expect (provider/dock 'sample "placement" (provider/retry 2)))
  (expect-raises condition? (provider/banner 'ad "" #f))
  (expect-raises condition? (provider/banner 'ad "  " #f))
  (expect-raises condition? (provider/retry 0))
  (expect-raises condition? (provider/retry 1.5))
  (expect-raises condition? (provider/dock 'ad "placement" 'retry)))

(test "moi-adivery direct SDKs and reviewed classpaths"
  ;; The app resolves the transitive graph. Check the manifest and any
  ;; supplied release locks without assuming particular indirect versions.
  (define spec (json:parse (call-with-input-file "moi-package.json" get-string-all)))
  (define android (json:ref (json:ref spec "native") "android"))
  (expect (not (json:ref android "constraints")))
  (expect (json:ref android "optionalClasses") =>
    '#("com.mbridge.msdk.nativex.view.MBMediaView" "com.mbridge.msdk.video.bt.module.orglistener.g"))
  (expect (json:ref android "maven") => '#("com.adivery:sdk:4.10.0"))
  (expect (json:ref (json:ref android "metadata") "org.moi.adivery.APP_ID") => "$adiveryAppId")
  (for-each
    (lambda (path)
      (define lock (json:parse (call-with-input-file path get-string-all)))
      (expect (zero? (vector-length (json:ref lock "constraints"))))
      (for-each (lambda (cp)
                  (let ([graph (json:ref (json:ref lock cp) "graph")])
                    (vector-for-each (lambda (pin) (expect (json:ref graph pin)))
                                     (json:ref android "maven"))))
                '("releaseCompileClasspath" "releaseRuntimeClasspath")))
    (command-line-arguments)))
