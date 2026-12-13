# piki

## Tables

| Name | Columns | Comment | Type |
| ---- | ------- | ------- | ---- |
| [EVENT_PUBLICATION](EVENT_PUBLICATION.md) | 9 |  | BASE TABLE |
| [admin_audit_logs](admin_audit_logs.md) | 8 |  | BASE TABLE |
| [announcement_deliveries](announcement_deliveries.md) | 8 |  | BASE TABLE |
| [announcements](announcements.md) | 19 |  | BASE TABLE |
| [common_rule_domains](common_rule_domains.md) | 12 |  | BASE TABLE |
| [developers](developers.md) | 3 | 운영 통계 대시보드 집계 제외 대상(개발진) 유저 | BASE TABLE |
| [domain_access_policies](domain_access_policies.md) | 5 |  | BASE TABLE |
| [extraction_identity_settings](extraction_identity_settings.md) | 3 |  | BASE TABLE |
| [extraction_models](extraction_models.md) | 3 |  | BASE TABLE |
| [extraction_rule_revisions](extraction_rule_revisions.md) | 11 |  | BASE TABLE |
| [extraction_rule_sources](extraction_rule_sources.md) | 4 |  | BASE TABLE |
| [extraction_rules](extraction_rules.md) | 8 |  | BASE TABLE |
| [folder_wishes](folder_wishes.md) | 6 |  | BASE TABLE |
| [folders](folders.md) | 7 |  | BASE TABLE |
| [friendships](friendships.md) | 6 |  | BASE TABLE |
| [giveaway_entries](giveaway_entries.md) | 9 |  | BASE TABLE |
| [item_parse_requests](item_parse_requests.md) | 11 |  | BASE TABLE |
| [item_quota_settings](item_quota_settings.md) | 6 |  | BASE TABLE |
| [item_snapshots](item_snapshots.md) | 13 |  | BASE TABLE |
| [items](items.md) | 6 |  | BASE TABLE |
| [notification_templates](notification_templates.md) | 5 |  | BASE TABLE |
| [notifications](notifications.md) | 15 |  | BASE TABLE |
| [source_platforms](source_platforms.md) | 4 |  | BASE TABLE |
| [tournament_histories](tournament_histories.md) | 10 |  | BASE TABLE |
| [tournament_items](tournament_items.md) | 10 |  | BASE TABLE |
| [tournament_users](tournament_users.md) | 9 |  | BASE TABLE |
| [tournaments](tournaments.md) | 13 |  | BASE TABLE |
| [user_blocks](user_blocks.md) | 6 |  | BASE TABLE |
| [user_daily_activity](user_daily_activity.md) | 3 |  | BASE TABLE |
| [user_details](user_details.md) | 7 |  | BASE TABLE |
| [user_devices](user_devices.md) | 7 |  | BASE TABLE |
| [user_milestone_announcements](user_milestone_announcements.md) | 2 | 사용자 수 마일스톤 알림 발송 기록 — 임계값당 1회 발송 보장 | BASE TABLE |
| [user_reports](user_reports.md) | 8 |  | BASE TABLE |
| [users](users.md) | 8 |  | BASE TABLE |
| [wish_external_entries](wish_external_entries.md) | 6 |  | BASE TABLE |
| [wish_memos](wish_memos.md) | 7 |  | BASE TABLE |
| [wishes](wishes.md) | 7 |  | BASE TABLE |

## Relations

```mermaid
erDiagram

"friendships" }o--|| "users" : "Additional Relation"
"user_blocks" }o--|| "users" : "Additional Relation"
"user_reports" }o--|| "users" : "Additional Relation"
"user_reports" }o--|| "users" : "Additional Relation"
"tournaments" }o--|| "tournament_users" : "Additional Relation"
"tournaments" }o--o| "tournaments" : "Additional Relation"
"tournament_items" }o--o| "item_snapshots" : "Additional Relation"
"tournament_items" }o--o| "item_snapshots" : "Additional Relation"
"tournament_histories" }o--|| "tournament_items" : "Additional Relation"
"tournament_histories" }o--|| "tournament_items" : "Additional Relation"
"tournament_histories" }o--|| "tournament_items" : "Additional Relation"
"announcement_deliveries" }o--|| "announcements" : "Detected Relation"
"announcement_deliveries" }o--|| "users" : "Detected Relation"
"developers" |o--|| "users" : "Detected Relation"
"extraction_rule_revisions" }o--|| "extraction_rules" : "Detected Relation"
"extraction_rule_sources" }o--|| "extraction_rules" : "Detected Relation"
"folder_wishes" }o--|| "folders" : "Detected Relation"
"folder_wishes" }o--|| "wishes" : "Detected Relation"
"folders" }o--|| "users" : "Detected Relation"
"friendships" }o--|| "users" : "Detected Relation"
"giveaway_entries" |o--|| "users" : "Detected Relation"
"item_snapshots" }o--|| "items" : "Detected Relation"
"notifications" }o--|| "users" : "Detected Relation"
"notifications" }o--o| "tournaments" : "Detected Relation"
"notifications" }o--o| "tournament_items" : "Detected Relation"
"notifications" }o--o| "wishes" : "Detected Relation"
"tournament_histories" }o--|| "tournaments" : "Detected Relation"
"tournament_histories" }o--o| "tournament_users" : "Detected Relation"
"tournament_items" }o--|| "tournaments" : "Detected Relation"
"tournament_items" }o--|| "users" : "Detected Relation"
"tournament_items" }o--o| "items" : "Detected Relation"
"tournament_users" }o--|| "tournaments" : "Detected Relation"
"tournament_users" }o--|| "users" : "Detected Relation"
"user_blocks" }o--|| "users" : "Detected Relation"
"user_daily_activity" }o--|| "users" : "Detected Relation"
"user_details" |o--|| "users" : "Detected Relation"
"user_devices" }o--|| "users" : "Detected Relation"
"wish_external_entries" }o--|| "wishes" : "Detected Relation"
"wish_memos" }o--|| "wishes" : "Detected Relation"
"wishes" }o--|| "users" : "Detected Relation"
"wishes" }o--o| "items" : "Detected Relation"

"EVENT_PUBLICATION" {
  varchar_36_ ID PK
  varchar_512_ LISTENER_ID
  varchar_512_ EVENT_TYPE
  varchar_4000_ SERIALIZED_EVENT
  timestamp_6_ PUBLICATION_DATE
  timestamp_6_ COMPLETION_DATE
  varchar_20_ STATUS
  int COMPLETION_ATTEMPTS
  timestamp_6_ LAST_RESUBMISSION_DATE
}
"admin_audit_logs" {
  bigint id PK
  varchar_50_ actor
  varchar_50_ action
  varchar_500_ detail
  varchar_45_ client_ip
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
}
"announcement_deliveries" {
  bigint id PK
  bigint announcement_id
  binary_16_ user_id
  varchar_20_ status
  varchar_50_ fcm_code
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
}
"announcements" {
  bigint id PK
  varchar_255_ title
  text body
  varchar_50_ target
  int recipient_count
  varchar_20_ status
  datetime_6_ sent_at
  varchar_50_ sent_by
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
  datetime_6_ scheduled_at
  int total_count
  int success_count
  int failure_count
  int skipped_count
  tinyint_1_ push_enabled
  varchar_255_ push_title
  varchar_255_ push_body
}
"common_rule_domains" {
  bigint id PK
  varchar_253_ domain
  varchar_2048_ sample_url
  varchar_500_ product_name
  int current_price
  int original_price
  varchar_200_ memo
  varchar_50_ confirmed_by
  datetime_6_ confirmed_at
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
}
"developers" {
  binary_16_ user_id PK
  varchar_100_ note
  datetime_6_ created_at
}
"domain_access_policies" {
  varchar_255_ domain PK
  varchar_16_ access
  varchar_255_ reason
  varchar_255_ permission_ref
  datetime_6_ updated_at
}
"extraction_identity_settings" {
  tinyint id PK
  varchar_40_ identity
  datetime_6_ updated_at
}
"extraction_models" {
  varchar_16_ target PK
  varchar_100_ model
  datetime_6_ updated_at
}
"extraction_rule_revisions" {
  bigint id PK
  bigint extraction_rule_id
  varchar_16_ change_type
  varchar_100_ label
  text rule_json
  varchar_2048_ sample_url
  tinyint_1_ enabled
  varchar_50_ actor
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
}
"extraction_rule_sources" {
  char_16_ source_id PK
  bigint extraction_rule_id
  datetime_6_ created_at
  datetime_6_ last_read_at
}
"extraction_rules" {
  bigint id PK
  varchar_100_ label
  text rule_json
  varchar_2048_ sample_url
  tinyint_1_ enabled
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
}
"folder_wishes" {
  bigint id PK
  bigint folder_id
  bigint wish_id
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
}
"folders" {
  bigint id PK
  binary_16_ user_id
  varchar_100_ name
  tinyint_1_ is_public
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
}
"friendships" {
  bigint id PK
  binary_16_ user_id
  binary_16_ friend_id
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
}
"giveaway_entries" {
  bigint id PK
  binary_16_ user_id
  varchar_30_ instagram_id
  varchar_254_ email
  varchar_255_ capture_image_key
  tinyint_1_ marketing_agreed
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
}
"item_parse_requests" {
  bigint id PK
  varchar_32_ slot_type
  bigint slot_id
  varchar_16_ purpose
  varchar_16_ input_type
  varchar_768_ input_value
  varchar_768_ normalized_input
  varchar_16_ status
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
}
"item_quota_settings" {
  tinyint id PK
  tinyint_1_ enabled
  int user_limit
  int capacity_limit
  int capacity_alert_percent
  datetime_6_ updated_at
}
"item_snapshots" {
  bigint id PK
  bigint item_id
  varchar_512_ name
  varchar_2048_ image_url
  int price
  int original_price
  varchar_8_ currency
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
  varchar_16_ method
  binary_16_ created_by
  tinyint_1_ user_input
}
"items" {
  bigint id PK
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
  varchar_768_ canonical_url
  varchar_16_ source_type
}
"notification_templates" {
  varchar_64_ type PK
  varchar_255_ title_template
  varchar_500_ body_template
  datetime_6_ updated_at
  tinyint_1_ push_enabled
}
"notifications" {
  bigint id PK
  binary_16_ user_id
  varchar_50_ type
  varchar_255_ title
  varchar_255_ body
  bigint ref_id
  tinyint_1_ is_read
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
  varchar_20_ kind
  bigint tournament_id
  bigint tournament_item_id
  varchar_2048_ actor_image_url
  bigint wish_id
}
"source_platforms" {
  varchar_255_ domain PK
  varchar_255_ display_name
  tinyint_1_ is_hosting
  datetime_6_ updated_at
}
"tournament_histories" {
  bigint id PK
  bigint tournament_id
  int current_round
  bigint first_tournament_item_id
  bigint second_tournament_item_id
  bigint selected_tournament_item_id
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
  bigint tournament_user_id
}
"tournament_items" {
  bigint id PK
  bigint tournament_id
  binary_16_ user_id
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
  bigint snapshot_id
  bigint item_id
  tinyint live
  bigint active_snapshot_id
}
"tournament_users" {
  bigint id PK
  bigint tournament_id
  binary_16_ user_id
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
  datetime_6_ completed_at
  varchar_10_ nickname
  varchar_50_ status
}
"tournaments" {
  bigint id PK
  bigint owner_tournament_user_id
  varchar_255_ name
  varchar_50_ status
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
  varchar_6_ invite_code
  datetime_6_ invite_expires_at
  datetime_6_ play_link_expires_at
  bigint source_tournament_id
  varchar_6_ active_invite_code
  datetime_6_ started_at
}
"user_blocks" {
  bigint id PK
  binary_16_ user_id
  binary_16_ blocked_id
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
}
"user_daily_activity" {
  binary_16_ user_id PK
  date active_date PK
  datetime_6_ created_at
}
"user_details" {
  binary_16_ user_id PK
  varchar_20_ provider
  varchar_255_ social_id
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
  varchar_255_ email
}
"user_devices" {
  bigint id PK
  binary_16_ user_id
  varchar_255_ device_id
  varchar_512_ fcm_token
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
}
"user_milestone_announcements" {
  bigint threshold PK
  datetime_6_ announced_at
}
"user_reports" {
  bigint id PK
  binary_16_ reporter_id
  binary_16_ reported_id
  varchar_50_ reason
  varchar_300_ detail
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
}
"users" {
  binary_16_ id PK
  varchar_10_ nickname
  varchar_2048_ profile_image
  varchar_10_ identity_type
  tinyint_1_ is_profile_public
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
}
"wish_external_entries" {
  bigint id PK
  bigint wish_id
  varchar_16_ entry_point
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
}
"wish_memos" {
  bigint id PK
  bigint wish_id
  varchar_100_ content
  datetime_6_ written_at
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
}
"wishes" {
  bigint id PK
  binary_16_ user_id
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
  bigint item_id
  tinyint live
}
```

---

> Generated by [tbls](https://github.com/k1LoW/tbls)
