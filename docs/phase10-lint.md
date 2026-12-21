# Android lint reconciliation · 19 December

Reproduced the Phase 1 tree from Git archive f50af89 in ignored build/lintPhase1. Used the same installed Gradle wrapper and SDK with lintDebug. Offline metadata yielded 112 with a different WorkManager recommendation. The comparable rerun in build/lintOnline.log reproduced 115 with the same four version notices as the pilot. Preserved the pilot XML before building. Matched a multiset of issue ID, source filename and message. This keeps repeated warnings while ignoring line shifts. Changed messages count on both sides.

| Warning | Phase 1 | Pilot | New | Resolved | Closure |
|---|---:|---:|---:|---:|---:|
| UnusedResources |72|99|35|8|99|
| UnusedAttribute |17|17|0|0|12|
| SetTextI18n |14|3|3|14|0|
| Overdraw |3|4|1|0|0|
| UseCompoundDrawables |2|4|2|0|4|
| GradleDependency |3|3|0|0|4|
| AndroidGradlePluginVersion |1|1|0|0|1|
| UseTomlInstead |2|2|0|0|2|
| VectorRaster |1|1|0|0|1|
| Total |115|134|41|22|123|

All are lint warnings. Zero errors. New and Resolved compare the pilot with Phase 1. The 19 December result has 38 additions and 30 removals relative to Phase 1 by this method. The 18 December build had 122 warnings. Comparing the new XML with the archived pilot yields 12 removals and one new dependency recommendation for androidx.activity:activity-ktx 1.13.0 to 1.13.1. This is a version notice from lint metadata. The dependency declaration is unchanged. No new suppressions. None of these IDs flags a security or lifecycle violation.

* **Performance and readability.** Removed the welcome repaint and three dashboard repaints over the same window background. Login, section and workspace headings use ViewCompat on API 24+. The twelve font attributes are intentional framework equivalents of the support definitions. The overlarge orbits vector is unused, so no runtime raster cost was observed.
* **Text.** The three pilot CatalogEditor numeric conversions replaced two literal diagnostics there. Earlier concatenations or literals also disappeared in the dashboards, appointment dialogs, login, pass dialogs and shared account. Moved editable ASCII numeric defaults and formatted Help text into resources. An intermediate plural candidate was resolved by labeling the daily value before its count.
* **Layout.** Login and welcome joined the metric and shortcut compound drawable suggestions. Each keeps independent logo/icon sizing and text styling. Separate children allow the icon to retain its bounds as text grows. Review layout depth if profiling identifies these rows as a bottleneck.
* **Maintenance.** Keep the two existing direct pins and four update notices for a tested build upgrade. The 99 unused resources are packaging and source hygiene debt. Most existed previously. Leave shared design families and legacy art intact pending a separate resource cleanup with variant and licensing checks. No unverified dependency upgrades.

## Newly unused in the pilot

- atelier_components.xml — `atelier_steel`, `atelier_vehicle_radius`
- bg_minimal_orbits.xml — `bg_minimal_orbits`
- bg_welcome_minimal.xml — `bg_welcome_minimal`
- dimens_components.xml — `spacing_md`
- dimens_typography.xml — `text_body_large`, `text_heading_medium`
- dimens_welcome.xml — `welcome_brand_size`, `welcome_button_height`, `welcome_content_max_width`, `welcome_feature_height`, `welcome_feature_radius`, `welcome_feature_text_size`, `welcome_headline_size`, `welcome_logo_size`
- ic_nova_hero_orbits.xml — `ic_nova_hero_orbits`
- ic_v2_ai_signature.xml — `ic_v2_ai_signature`
- ic_v2_moon.xml — `ic_v2_moon`
- ic_v2_more_v2.xml — `ic_v2_more_v2`
- ic_v2_sun.xml — `ic_v2_sun`
- strings_admin_dashboard.xml — `admin_services`, `admin_workspace`
- strings_auth.xml — `auth_logo_description`
- strings_dashboard.xml — `dash_bookings`, `dash_customer`
- strings_native_v2.xml — `v2_analytics`, `v2_more`
- strings_qa_labels.xml — `qa_label_nova_ai`, `qa_message_use_the_credentials_for_this_workspace`
- strings_staff_dashboard.xml — `staff_bays`, `staff_workspace`
- strings_web_ui.xml — `nova_ui_auth_tagline`
- styles_typography.xml — `TextAppearance_QueueNova_BodyLarge`, `TextAppearance_QueueNova_HeadingMedium`
- styles_welcome.xml — `Widget_QueueNova_WelcomeFeature`

## Unused warnings removed in the pilot

- strings_web_ui.xml — `nova_ui_ai_disabled`, `nova_ui_ai_example_one`, `nova_ui_ai_example_two`, `nova_ui_ai_heading`, `nova_ui_ai_notice`, `nova_ui_ai_offline_pending`, `nova_ui_ai_pending`, `nova_ui_ai_suggestions`

The eight removed string findings relate to retiring the former assistant copy. No model or replacement assistant behavior was introduced.
