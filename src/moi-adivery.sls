(library (moi-adivery)
  (export banner dock retry rewarded)
  (import (chezscheme)
          (prefix (moi view) view/)
          (prefix (moi json) json/))

  (define-record-type request (fields serial))

  ;; Pass a new positive number after a failed request. Repainting an
  ;; unchanged element must never trigger another ad request.
  (define (retry serial)
    (unless (and (integer? serial) (exact? serial) (<= 1 serial 9007199254740991))
      (error 'retry "expected a positive, increasing request number" serial))
    (make-request serial))

  (define (unit placement)
    (unless (and (string? placement) (< 0 (string-length placement) 2049)
                 (not (exists char-whitespace? (string->list placement))))
      (error 'adivery "expected a nonempty placement ID without whitespace"))
    placement)
  (define (settings placement action)
    (unless (or (not action) (request? action))
      (error 'banner "expected #f or an Adivery retry request"))
    (json/stringify
      (json/object (cons "unit" (unit placement))
                   (cons "serial" (if action (request-serial action) 0)))))

  (define (rewarded key placement serial action owner)
    (unless (memq action '(prepare show cancel)) (error 'rewarded "expected prepare, show or cancel"))
    (view/native-service key "moi-adivery-reward"
      (json/stringify (json/object (cons "unit" (unit placement))
                                   (cons "serial" (request-serial (retry serial)))
                                   (cons "action" (symbol->string action))))
      owner))

  ;; Inline callers own layout and can collapse the slot while loading.
  (define (banner key placement action)
    (view/size 320 50 (view/native-view key "moi-adivery" (settings placement action))))

  ;; Mount once at the root. The host reserves space after a successful load.
  (define (dock key placement action)
    (view/native-dock key "moi-adivery" (settings placement action))))
