# tournament_items

## Description

<details>
<summary><strong>Table Definition</strong></summary>

```sql
CREATE TABLE `tournament_items` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tournament_id` bigint NOT NULL,
  `user_id` binary(16) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `deleted_at` datetime(6) DEFAULT NULL,
  `snapshot_id` bigint DEFAULT NULL,
  `item_id` bigint DEFAULT NULL,
  `live` tinyint GENERATED ALWAYS AS (if(((`deleted_at` is null) and (`snapshot_id` is null)),1,NULL)) VIRTUAL,
  `active_snapshot_id` bigint GENERATED ALWAYS AS (if((`deleted_at` is null),`snapshot_id`,NULL)) VIRTUAL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_tournament_items_tournament_id_item_id_live` (`tournament_id`,`item_id`,`live`),
  UNIQUE KEY `uk_tournament_items_active` (`tournament_id`,`active_snapshot_id`),
  KEY `idx_tournament_items_tournament_id` (`tournament_id`),
  KEY `idx_tournament_items_snapshot_id` (`snapshot_id`),
  KEY `idx_tournament_items_item_id` (`item_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
```

</details>

## Columns

| Name | Type | Default | Nullable | Extra Definition | Children | Parents | Comment |
| ---- | ---- | ------- | -------- | ---------------- | -------- | ------- | ------- |
| id | bigint |  | false | auto_increment | [tournament_histories](tournament_histories.md) [notifications](notifications.md) |  |  |
| tournament_id | bigint |  | false |  |  | [tournaments](tournaments.md) |  |
| user_id | binary(16) |  | false |  |  | [users](users.md) |  |
| created_at | datetime(6) |  | false |  |  |  |  |
| updated_at | datetime(6) |  | false |  |  |  |  |
| deleted_at | datetime(6) |  | true |  |  |  |  |
| snapshot_id | bigint |  | true |  |  | [item_snapshots](item_snapshots.md) |  |
| item_id | bigint |  | true |  |  | [items](items.md) |  |
| live | tinyint |  | true | GENERATED ALWAYS AS if(((`deleted_at` is null) and (`snapshot_id` is null)),1,NULL) VIRTUAL |  |  |  |
| active_snapshot_id | bigint |  | true | GENERATED ALWAYS AS if((`deleted_at` is null),`snapshot_id`,NULL) VIRTUAL |  | [item_snapshots](item_snapshots.md) |  |

## Constraints

| Name | Type | Definition |
| ---- | ---- | ---------- |
| PRIMARY | PRIMARY KEY | PRIMARY KEY (id) |
| uk_tournament_items_active | UNIQUE | UNIQUE KEY uk_tournament_items_active (tournament_id, active_snapshot_id) |
| uq_tournament_items_tournament_id_item_id_live | UNIQUE | UNIQUE KEY uq_tournament_items_tournament_id_item_id_live (tournament_id, item_id, live) |

## Indexes

| Name | Definition |
| ---- | ---------- |
| idx_tournament_items_item_id | KEY idx_tournament_items_item_id (item_id) USING BTREE |
| idx_tournament_items_snapshot_id | KEY idx_tournament_items_snapshot_id (snapshot_id) USING BTREE |
| idx_tournament_items_tournament_id | KEY idx_tournament_items_tournament_id (tournament_id) USING BTREE |
| PRIMARY | PRIMARY KEY (id) USING BTREE |
| uk_tournament_items_active | UNIQUE KEY uk_tournament_items_active (tournament_id, active_snapshot_id) USING BTREE |
| uq_tournament_items_tournament_id_item_id_live | UNIQUE KEY uq_tournament_items_tournament_id_item_id_live (tournament_id, item_id, live) USING BTREE |

## Relations

```mermaid
erDiagram

"tournament_histories" }o--|| "tournament_items" : "Additional Relation"
"tournament_histories" }o--|| "tournament_items" : "Additional Relation"
"tournament_histories" }o--|| "tournament_items" : "Additional Relation"
"notifications" }o--o| "tournament_items" : "Detected Relation"
"tournament_items" }o--|| "tournaments" : "Detected Relation"
"tournament_items" }o--|| "users" : "Detected Relation"
"tournament_items" }o--o| "item_snapshots" : "Additional Relation"
"tournament_items" }o--o| "items" : "Detected Relation"
"tournament_items" }o--o| "item_snapshots" : "Additional Relation"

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
```

---

> Generated by [tbls](https://github.com/k1LoW/tbls)
