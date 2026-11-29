# AEGIS ONE — A3 UI Architecture and Security Capability Plan

Status: implementation baseline; no merge, deployment, or device installation authorized.

## 1. Architecture principles

- Preserve the current native Android Views stack for the first modular UI release; do not add Compose or third-party UI dependencies without a demonstrated need.
- Separate presentation, navigation, feature orchestration, platform capability adapters, and security engines.
- Every destination is a real screen with its own view lifecycle and state; navigation must never be implemented as scrolling to a section.
- Reusable UI components render explicit state and never make security verdicts.
- No fabricated security score, clean bill of health, malware verdict, scan coverage, or encryption claim.
- Least privilege: request only permissions necessary for a user-visible feature.
- Keep security-sensitive work in core/platform modules; UI invokes typed use cases and displays evidence.
- Local-first by default. Network reputation, threat intelligence, account sync, and remote operations remain disabled until their data flows, consent, trust model, and operational controls are designed and tested.

## 2. Shared design system

Create a single source of truth for:
- Color roles: background, surface, elevated surface, primary, secondary, success, warning, critical, informational, outline, and disabled.
- Typography roles: display, screen title, section title, body, supporting text, label, and monospace evidence.
- Spacing scale, corner radii, elevation, icon sizes, touch targets, and responsive breakpoints.
- Semantic status presentation: PASS, REVIEW, ACTION REQUIRED, UNKNOWN, UNAVAILABLE, RUNNING, and FAILED.
- Light/dark theme behavior, contrast, content descriptions, focus order, and accessible touch targets.

## 3. Application shell

Shared shell components:
- AppHeader: brand, current destination title, navigation affordance, optional search/notifications/profile actions.
- NavigationDrawer: grouped destinations and clear current-selection state.
- BottomNavigation: primary phone destinations; secondary destinations remain in the drawer.
- TabletSidebar: persistent navigation on wider layouts.
- PageContainer: consistent content width, safe insets, scrolling, and spacing.
- Breadcrumbs: optional on deep/secondary destinations.
- AppFooter: app version, local/privacy status, and About/Help entry points.
- NavigationHost: owns destination changes and back-stack behavior.

Phone layout uses header + destination content + bottom navigation. Wider layouts use header + persistent sidebar + destination content. The shell must handle back navigation, state restoration, and configuration changes without duplicating feature work.

## 4. Reusable component library

### Cards and panels
SecurityStatusCard, DeviceInfoCard, ScanSummaryCard, RiskCard, AlertCard, StatisticCard, FeatureCard, EvidenceCard.

### Widgets
ScanProgressWidget, ProtectionCoverageWidget, RiskIndicator, ActivityTimeline, PermissionSummary, StorageSummary, BatterySummary, NetworkStatusWidget.

Widgets must show source, timestamp, scope, and unknown/unavailable states where applicable. A gauge must not imply a measured score when no defensible metric exists.

### Controls and feedback
PrimaryButton, SecondaryButton, IconButton, StatusChip, SearchField, FilterChips, Tabs, SwitchRow, FormField, ConfirmationDialog, BottomSheet, LoadingState, EmptyState, ErrorState, InlineNotice, Snackbar.

### Graphics and icon families
Shield, lock, key, fingerprint, virus, bug, file, app, device, network, privacy, alert, history, settings, and help. Every non-decorative icon needs an accessible label.

## 5. Independent screen inventory

1. Splash / startup integrity status
2. Welcome / first-run disclosure
3. Dashboard / security overview
4. Antivirus overview
5. File and malware inspection
6. Installed-app security review
7. System security and device information
8. Anti-theft and emergency alarm
9. Security events / scan history
10. Quarantine (only after safe quarantine semantics and recovery are implemented)
11. Network and connection checks (only within Android's supported visibility)
12. Privacy and permission review
13. Encryption and vault
14. Authentication / Login
15. Registration / account creation
16. Settings
17. Notifications and alert preferences
18. About, Help, diagnostics, and security disclosures
19. Scan detail and finding detail
20. Update and integrity status

Login and registration screens are presentation-only until a secure identity design and backend or local credential model is approved. They must not simulate successful authentication.

## 6. Feature migration order

Migrate existing functions without changing their security semantics:
- System posture checks -> System Security screen and Dashboard summary.
- Local file inspection -> Malware Inspection screen, preserving bounded file size, SHA-256, EICAR test marker, signature/extension checks, and explicit limitations.
- Launcher-visible app metadata review -> App Security screen, preserving package-visibility limitations and describing declarations as indicators, not detections.
- User-triggered 10-second audible alarm -> Anti-theft screen, preserving foreground-only behavior and explicit stop action.
- Android security settings shortcut -> System Security / Anti-theft actions.

Each migration requires behavior-preservation tests and navigation/lifecycle tests. No feature is to be represented as functional until its underlying use case exists and has a passing test.

## 7. Security capability roadmap

### Foundation
- Hardware-backed Android Keystore where supported; key attestation only where verifiable and useful.
- AES-256-GCM for authenticated data encryption with unique nonces; envelope encryption and key separation for vault use.
- Android platform cryptographic primitives; no custom cryptographic algorithms.
- BiometricPrompt with cryptographic key authorization where appropriate; secure credential handling and rate limits.
- Encrypted local audit records with integrity protection and explicit retention.
- Secure defaults, backup exclusion for secrets, dependency/SBOM review, signed release artifacts, reproducible build evidence where practical.

### Threat inspection
- Local file hashing and bounded static indicators.
- Signed, versioned threat definitions with rollback protection if a threat-intelligence distribution channel is later implemented.
- Safe archive/decompression limits, file-type validation, parser isolation, and resource/time bounds.
- App inventory and permission-risk analysis within Android package visibility rules.
- Findings with provenance, confidence, timestamps, and remediation guidance.
- Fuzzing and malformed-input tests for parsers and security boundaries.

### Device posture and privacy
- Screen-lock, patch-level, debugging/developer-option, and exposed encryption signals.
- Network configuration checks only for observable properties.
- Permission and privacy review using supported Android APIs.
- User-visible activity log, consent, data minimization, and local deletion controls.

### Anti-theft and response
- Foreground audible alarm and guided use of native Android Find Hub/device protection.
- Optional future Device Admin/Device Owner capabilities only with explicit user/enterprise provisioning and documented limitations.
- No covert tracking, silent collection, bypass of Android sandbox, or claims of remote lock/wipe without an authorized supported implementation.

### Operational security
- Signed releases, signing-key custody, dependency pinning, SBOM, vulnerability scanning, secret scanning, CI gates, crash-safe updates, rollback strategy, and vulnerability disclosure process.
- Separate development/test fixtures from production keys and user data.
- Test on supported API levels and physical OEM devices before release.

## 8. Verification gates

For each screen and migrated feature:
- Unit tests for state transitions, policy decisions, parsers, and cryptographic wrappers.
- Instrumentation tests for navigation, rotation/recreation, back stack, accessibility labels, and user actions.
- Regression tests proving the existing system check, file inspection, app review, alarm start/stop, and settings shortcut still work.
- Static analysis, Android Lint, dependency/SBOM checks, secret scan, and exact-SHA CI.
- APK package identity, manifest, permissions, signing certificate, and artifact SHA-256 recorded.
- Physical-device validation is a separate gate. CI success does not prove Play Protect acceptance or OEM behavior.

## 9. Explicit non-goals and constraints

- No claim to be the world's most powerful security product or to outperform established products without independent comparative evidence.
- No claim to replace Google Play Protect, Android platform security, or OEM security services.
- No root exploits, privileged APIs, stealth behavior, spyware-like monitoring, or excessive permissions.
- No paid services required for the baseline.
- No merge, deployment, or APK installation as part of this UI implementation step.
- The previously reported Samsung/Play Protect malicious-app warning remains a release blocker and must be investigated independently of the UI redesign.

## 10. Definition of done for the UI foundation

- Shared tokens and reusable components are implemented and used by every destination.
- Real navigation changes destinations; no scroll-to-section quick links remain.
- Phone and tablet shell layouts are verified.
- Every listed implemented screen has loading, empty, error, and appropriate status states.
- Existing security functions pass behavior-preservation regression tests.
- Exact commit SHA and CI run results are recorded; physical-device and warning investigation remain explicitly separate.
