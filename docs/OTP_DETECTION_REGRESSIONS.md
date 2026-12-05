# OTP detection regression ledger

## Numeric notification metadata must not borrow body authentication context

Observed on 2026-09-03 on a physical Android notification:

```text
244080
923030は、Amazonのワンタイムパスワードです。
誰とも共有しないでください。
```

Correct OTP: `923030`  
Historical false positive: `244080`

The failure was structural, not Amazon-specific. Android notification fields were concatenated with title/conversation metadata before body text, and the historical "numeric code before sensitive phrase" matcher could consume from the first number through a later authentication phrase.

Required invariants:

1. Evaluate each visible notification line independently before cross-line inference.
2. A bare numeric title, sender short code, conversation ID, phone number, or similar metadata line cannot borrow an authentication phrase from another body field.
3. When structured Android `Notification` fields are available, cross-line inference uses body fields and excludes `EXTRA_TITLE` / `EXTRA_TITLE_BIG`.
4. A title containing its own explicit authentication phrase remains eligible during line-local evaluation.
5. Accessibility notification ingestion applies the same body-only cross-line rule when it receives the underlying `Notification` object.
6. The core pre-phrase numeric matcher must enumerate each numeric token independently. Matching an earlier number must not consume and hide a later, closer numeric candidate.
7. Candidate ranking selects primarily by authentication-phrase proximity; six-digit shape is only a weak tiebreaker.
8. Do not add provider-specific exceptions for this class of failure.

Regression coverage includes the exact example above, a split-body variant where `923030` and the one-time-password phrase are on separate body lines, and a flattened single-line variant containing both numeric candidates.

## MessagingStyle body text must remain visible without replaying old OTPs

Android messaging notifications may expose the newest body through `Notification.MessagingStyle` / `Notification.EXTRA_MESSAGES` rather than relying only on flattened `EXTRA_TEXT`, `EXTRA_BIG_TEXT`, or `EXTRA_TEXT_LINES` values. OTP ingestion needs a structured fallback, but importing an entire conversation would make expired OTP messages eligible again whenever that conversation posts a later notification.

Required invariants:

1. Use the public MessagingStyle extraction API rather than depending on private Bundle key layouts.
2. Treat the **latest current MessagingStyle Message only** as body fallback when flattened public body fields are insufficient.
3. Conversation title/sender metadata remains outside cross-line body inference.
4. Do not replay older entries from the current `messages` list merely because they remain bundled with the latest notification.
5. Do not add `EXTRA_HISTORIC_MESSAGES` to OTP input. Historical conversation entries can contain expired authentication codes and are not evidence that an old code is current.
6. A malformed or OEM-specific MessagingStyle payload must not crash notification ingestion; ordinary public text fields remain the fallback.
7. Standard NotificationListener and Accessibility ingestion must share the same structured body representation whenever the underlying `Notification` object is available.

Instrumentation coverage constructs a MessagingStyle notification with numeric conversation metadata, an older OTP message, and a newer OTP message, then removes the usual flattened body extras. The structured body fallback must exclude the numeric conversation title and the older OTP while preserving and selecting the newest OTP.

## Rakuten Card transaction authentication

Match only the issuer-labelled transaction format with JPY amount, explicit `入力内容は`, and exactly eight digits followed by a sentence terminator. Do not add bare `入力内容` as a generic detection phrase. Preserve the user-editable phrase-list opt-out. Test with synthetic numbers only; the amount and telephone number must never be selected. Unrelated input values, other issuers, and wrong-length numbers must not trigger this rule.

Persisted-list note: the issuer rule only works while `RAKUTEN_CARD_PHRASE` is in the user's sensitive list. Phrase-default version 3 inserts it once into customized lists derived from a default profile (see `PROJECT_CONTINUITY.md`); a user who deletes it afterwards keeps it deleted.

## Japanese/English corpus

`app/src/test/resources/fork_detection_corpus.tsv` is run line by line through `NotificationCodeSelector` by `ForkDetectionCorpusTest`. Format: `expected<TAB>message`, `-` for "no code", `\n` for a notification line break, synthetic digits only. Append real failures there before touching heuristics.

Rules added with the corpus (2026-12-05):

1. English imperative form `Use|Enter|Type <4-10 alnum with a digit> to|for verify|confirm|authenticate|sign in|log in|complete …` is a built-in candidate source. Both the verb before and the authentication purpose after the token are required, so `Text YES to 12345 to confirm` subscription prompts do not match. It still passes the local competing-identifier checks.
2. After an authentication phrase, a `3 digits + space + 3 digits` group (`482 913`, also full-width space) is one code. The group must not be followed by another digit, so `123 4567` style values are not merged.
3. Package/parcel/locker/pickup/delivery codes and Japanese 受取/引換/ロッカー/宅配ボックス/お届け numbers are competing identifiers.
4. Upstream PR #242: a digit followed by a letter no longer ends the code scan, so 4-character alphanumeric codes such as `GW7C` / `4KAM` are found.
