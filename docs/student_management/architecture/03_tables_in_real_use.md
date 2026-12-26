# Student Directory: What Each Table Is For (Real Use)

A plain-language guide. For field-level detail see `01_student_directory_design.md` and `02_student_directory_schema.md`.

**Our example school:** Sunrise Public School (a tenant). Registrar: Meena. Principal: Mr. Rao. Nurse: Anita.
**Our example student:** Aarav Sharma, joining Class 5.

## 1. One story, start to finish

| Step | What happens in real life | Tables used |
|---|---|---|
| 1. Setup (once) | Mr. Rao lists the school's classes (Class 1 to 12), the documents the school asks for (birth certificate, TC...), and gives Meena the registrar role. | `sd_standard`, `sd_document_type`, `sd_lookup_value` |
| 2. Aarav comes to enrol | Meena adds him with the minimum: name, date of birth, gender, class, father's mobile. The system first checks whether he is already in the school's records. | `sd_student`, `sd_parent`, `sd_duplicate_override` (only if she saves despite a warning) |
| 3. Filling the profile | Over the next days Meena adds his address, mother's details, previous school, emergency contact. She can stop and continue later. | `sd_personal`, `sd_address`, `sd_parent`, `sd_emergency_contact`, `sd_previous_institution`, `sd_completion` |
| 4. Documents | Parents bring the birth certificate and TC. Meena scans and uploads them and marks them Verified. | `sd_student_document`, `sd_document_file` |
| 5. Health | Aarav is allergic to peanuts. Anita (nurse) records it; the class teacher sees only a red "medical alert" flag. | `sd_health`, `sd_health_measurement`, flag on `sd_student` |
| 6. A special need of this school | Sunrise wants to record "Bus stop name". Mr. Rao adds it once as a custom field. | `sd_custom_field`, `sd_custom_field_value` |
| 7. Siblings | Aarav's sister Diya is already in Class 8 with the same father's mobile. Both show as possible siblings. A shared uncle's number alone would not suggest a match. | `sd_parent` (father or mother mobile) |
| 8. Printing | Aarav's father asks for a copy of the profile. Meena previews it and downloads a PDF. | `sd_access_log` |
| 9. A correction | His date of birth was typed wrongly. Meena fixes it and must give a reason; the old value is kept. | `sd_change_log` |
| 10. Registration time | Admission and Registration checks "is Aarav's profile ready?" and reads the missing list. | `sd_completion`, `sd_student.ready_for_registration` |
| 11. Leaving | Aarav takes a transfer certificate in 2032. Status changes to TC Issued. | `sd_student`, `sd_student_status_history` |
| 12. Three years later | His personal data is automatically made anonymous; nobody can open it any more. | `sd_student.exit_date`, `pseudonymised_at` |

## 2. How the tables connect (in one picture)
```
 sd_standard ──< sd_student >── (everything below belongs to one student)
                    │
   one each ────────┼──────── many each
   sd_personal      │         sd_parent (one per relationship)
   sd_address       │         sd_pickup_person
   sd_emergency_    │         sd_health_measurement
     contact        │         sd_student_document ──< sd_document_file
   sd_previous_     │                  └── of a type from sd_document_type
     institution    │         sd_custom_field_value ── of a field in sd_custom_field
   sd_health        │         sd_completion, sd_student_status_history,
                              sd_change_log, sd_access_log, sd_duplicate_override
```
`sd_student` is the centre: **every other table points back to one student and to one school (tenant)**. That is why a school never sees another school's students.

## 3. Each table: purpose, real example, why it matters

### The student and the school's lists
| Table | Purpose and example | Connects to | Why it matters |
|---|---|---|---|
| `sd_student` | One row per child: Student ID, admission number, name, date of birth, gender, class, status, completion %. Example: STU-000123, Aarav Sharma, Class 5, Active. | Parent of all other tables | The one record all modules trust. The Student ID never changes, even if the school renumbers admission numbers. |
| `sd_standard` | The tenant's own classes or courses: "Class 5", "B.Com Sem 1". | `sd_student.standard_id` | Meena can record Class 5 before Academic publishes sections 5-A and 5-B or assigns teachers. |
| `sd_student_status_history` | Dated record of status changes: Applicant, Active, TC Issued. Example: Active to TC Issued on 12 March 2032, reason "Moved to another city". | `sd_student` | Answers "when did he leave and why?" for certificates and audits. |
| `sd_lookup_value` | Dropdown choices: nationality, mother tongue, board. The platform gives common ones; a school can add its own. | Read by the section tables through the value code | Same spelling everywhere, so reports and searches work. |

### The profile sections
| Table | Purpose and example | Connects to | Why it matters |
|---|---|---|---|
| `sd_personal` | Identity details beyond the basics: nickname, mother tongue, blood group, Aadhaar (encrypted), photo. | `sd_student` (one each), photo links to `sd_student_document` | Needed for ID cards, certificates, government forms. Aadhaar and similar are encrypted. |
| `sd_address` | Current and permanent address, residence type, map pin. | `sd_student` (one each) | Transport planning, postal letters, government reports. |
| `sd_parent` | Parents and guardians, including a brother or sister. | `sd_student` (one per relationship) | A sister can be the main contact while an uncle pays fees. Pickup is a separate permission. Either number helps find duplicates. |
| `sd_emergency_contact` | Who to call if the child is hurt, may be a relative. | `sd_student` (one each) | Used on the emergency card. Must exist even if both parents are unreachable. |
| `sd_pickup_person` | Extra people allowed to collect the child: uncle, driver, with photo. | `sd_student` (many) | Safety at the school gate. |
| `sd_previous_institution` | Last school or college, board, last class, TC number. | `sd_student` (one each) | Proof of eligibility and a government requirement when joining after the first level. |
| `sd_health` | Allergies, medicines, conditions, disability, insurance. All encrypted. | `sd_student` (one each) | Saves lives in an emergency. Only people with health permission can open it; others see just the alert flag. |
| `sd_health_measurement` | Height and weight each year. Example: 138 cm, 34 kg on 10 April 2027. | `sd_student` (many) | Growth record without overwriting old values. |

### Documents
| Table | Purpose and example | Connects to | Why it matters |
|---|---|---|---|
| `sd_document_type` | The school's checklist: Birth certificate (must), TC (if not first admission), Address proof (optional). | Used by `sd_student_document` | Each school decides what it asks for. This drives the "documents missing" list. |
| `sd_student_document` | Aarav's birth certificate: number, issue date, status (Pending, Uploaded, Verified, Rejected). | `sd_student`, `sd_document_type` | Shows at a glance what is received and what is still pending. A rejected document carries the reason for the parent. |
| `sd_document_file` | The actual scanned files. Re-uploading a clearer scan adds a new version; the old one is kept. | `sd_student_document` | Files are stored safely outside the database, and nothing is lost by replacing a scan. |

### The school's own extra fields
| Table | Purpose and example | Connects to | Why it matters |
|---|---|---|---|
| `sd_custom_field` | "Bus stop name" (text), defined once for the school and the same for all its students. Max 20. | Defines fields for `sd_custom_field_value` | Rare, but lets a school add something unusual without a developer. |
| `sd_custom_field_value` | Aarav's answer: "Green Park gate". | `sd_student`, `sd_custom_field` | Keeps each student's answer; the rest of the system stays untouched. |

### Trust, history and housekeeping
| Table | Purpose and example | Connects to | Why it matters |
|---|---|---|---|
| `sd_completion` | Percent complete per section and a plain list: "Birth certificate pending". Example: Personal 90%, Documents 50%. | `sd_student` | Staff know what to chase; Admission knows when the profile is ready for registration. |
| `sd_change_log` | Every edit: who, when, old and new value, reason. Example: DOB 2016-05-12 changed to 2016-05-21 by Meena, "Birth certificate shows 21". | `sd_student` | Proof in disputes and audits. Sensitive values stay encrypted here too. Never edited or deleted. |
| `sd_access_log` | Who revealed an Aadhaar, previewed or downloaded a profile, and when. | `sd_student` | Children's data is sensitive; the school can show who looked at it. |
| `sd_duplicate_override` | When Meena saved a student despite a "looks like an existing student" warning, her reason is stored. | `sd_student` (twice: new and look-alike) | Stops silent double entries and explains the rare real twins or same-name cases. |

## 4. Who sees what in this story
- **Meena (registrar):** everything except Health and revealed Aadhaar.
- **Anita (nurse):** Health, plus the normal view.
- **Mr. Rao (principal):** everything, can reveal, sets the lists and custom fields.
- **Class teacher and accounts clerk:** do not open this app. In Attendance or Fee they see only name, photo, class, parent contact and the medical alert flag. If the school wants an accounts clerk to see only Parents, Mr. Rao gives that one section permission.

## 5. If a table were missing, what would break
| Missing | Real problem |
|---|---|
| `sd_standard` | No way to say which class or course the child joined. |
| `sd_parent` | No one to message; no sibling link; no fee payer. |
| `sd_document_*` | The school is back to paper files and "did we get the TC?" questions. |
| `sd_health` | Allergy information sits in someone's notebook. |
| `sd_change_log` | A wrong correction cannot be traced to who or why. |
| `sd_access_log` | No answer when a parent asks "who has seen my child's data?" |
| `sd_completion` | Admission cannot tell which profiles are ready. |
| `sd_custom_field*` | Each unusual school request needs a developer. |
