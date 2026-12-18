(library (moi-adivery)
  (export banner dock retry)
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

  (define (settings placement action)
    (unless (and (string? placement) (< 0 (string-length placement) 2049)
                 (not (exists char-whitespace? (string->list placement))))
      (error 'banner "expected a nonempty banner placement ID without whitespace"))
    (unless (or (not action) (request? action))
      (error 'banner "expected #f or an Adivery retry request"))
    (json/stringify
      (json/object (cons "unit" placement)
                   (cons "serial" (if action (request-serial action) 0)))))

  ;; Inline callers own layout and can collapse the slot while loading.
  (define (banner key placement action)
    (view/size 320 50 (view/native-view key "moi-adivery" (settings placement action))))

  ;; Mount once at the root. The host reserves space after a successful load.
  (define (dock key placement action)
    (view/native-dock key "moi-adivery" (settings placement action))))
