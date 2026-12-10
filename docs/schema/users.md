# users

## Description

<details>
<summary><strong>Table Definition</strong></summary>

```sql
CREATE TABLE `users` (
  `id` binary(16) NOT NULL COMMENT 'UUID V4',
  `nickname` varchar(10) COLLATE utf8mb4_unicode_ci NOT NULL,
  `profile_image` varchar(2048) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'https://api.dicebear.com/9.x/bottts/svg?seed=default',
  `identity_type` varchar(10) COLLATE utf8mb4_unicode_ci NOT NULL,
  `is_profile_public` tinyint(1) NOT NULL DEFAULT '1',
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `deleted_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  CONSTRAINT `users_chk_1` CHECK ((`identity_type` in (_utf8mb4'GUEST',_utf8mb4'MEMBER')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
```

</details>

## Columns

| Name | Type | Default | Nullable | Children | Parents | Comment |
| ---- | ---- | ------- | -------- | -------- | ------- | ------- |
| id | binary(16) |  | false | [friendships](friendships.md) [user_blocks](user_blocks.md) [user_reports](user_reports.md) [announcement_deliveries](announcement_deliveries.md) [developers](developers.md) [folders](folders.md) [giveaway_entries](giveaway_entries.md) [notifications](notifications.md) [tournament_items](tournament_items.md) [tournament_users](tournament_users.md) [user_daily_activity](user_daily_activity.md) [user_details](user_details.md) [user_devices](user_devices.md) [wishes](wishes.md) |  | UUID V4 |
| nickname | varchar(10) |  | false |  |  |  |
| profile_image | varchar(2048) | https://api.dicebear.com/9.x/bottts/svg?seed=default | false |  |  |  |
| identity_type | varchar(10) |  | false |  |  |  |
| is_profile_public | tinyint(1) | 1 | false |  |  |  |
| created_at | datetime(6) |  | false |  |  |  |
| updated_at | datetime(6) |  | false |  |  |  |
| deleted_at | datetime(6) |  | true |  |  |  |

## Constraints

| Name | Type | Definition |
| ---- | ---- | ---------- |
| PRIMARY | PRIMARY KEY | PRIMARY KEY (id) |
| users_chk_1 | CHECK | CHECK ((`identity_type` in (_utf8mb4\'GUEST\',_utf8mb4\'MEMBER\'))) |

## Indexes

| Name | Definition |
| ---- | ---------- |
| PRIMARY | PRIMARY KEY (id) USING BTREE |

## Relations

```mermaid
erDiagram

"friendships" }o--|| "users" : "Additional Relation"
"user_blocks" }o--|| "users" : "Additional Relation"
"user_reports" }o--|| "users" : "Additional Relation"
"user_reports" }o--|| "users" : "Additional Relation"
"announcement_deliveries" }o--|| "users" : "Detected Relation"
"developers" |o--|| "users" : "Detected Relation"
"folders" }o--|| "users" : "Detected Relation"
"friendships" }o--|| "users" : "Detected Relation"
"giveaway_entries" |o--|| "users" : "Detected Relation"
"notifications" }o--|| "users" : "Detected Relation"
"tournament_items" }o--|| "users" : "Detected Relation"
"tournament_users" }o--|| "users" : "Detected Relation"
"user_blocks" }o--|| "users" : "Detected Relation"
"user_daily_activity" }o--|| "users" : "Detected Relation"
"user_details" |o--|| "users" : "Detected Relation"
"user_devices" }o--|| "users" : "Detected Relation"
"wishes" }o--|| "users" : "Detected Relation"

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
"friendships" {
  bigint id PK
  binary_16_ user_id
  binary_16_ friend_id
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
}
"user_blocks" {
  bigint id PK
  binary_16_ user_id
  binary_16_ blocked_id
  datetime_6_ created_at
  datetime_6_ updated_at
  datetime_6_ deleted_at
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
"developers" {
  binary_16_ user_id PK
  varchar_100_ note
  datetime_6_ created_at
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
