# عقد واجهة برمجة التطبيقات (REST API Contract) — تطبيق المندوب الزراعي

هذا الملف يوثّق العقد الدقيق الذي يستخدمه `HttpSyncApiClient` داخل تطبيق **المندوب الزراعي** للاتصال بالخادم المركزي المستقبلي (يُبنى بشكل منفصل لاحقاً مع تطبيق الخبير ولوحة التحكم الإدارية).

> **الأمان:** يُشترط استخدام `https://` لجميع الخوادم البعيدة. يُسمح بـ `http://` محلياً فقط (`localhost`, `127.0.0.1`, `10.0.2.2`) أثناء التطوير.

---

## 1. رفع السجلات (Idempotent JSON Push)

- **Endpoint:** `POST /api/v1/field/sync/push`
- **Headers:**
  - `Content-Type: application/json; charset=UTF-8`
  - `Accept: application/json`
  - `Idempotency-Key: <queueId>`
  - `X-Installation-Id: <installationId>`
- **Request Body (`SyncPushEnvelope`):**
```json
{
  "queueId": "uuid-v7",
  "entityType": "FARM | FARM_BOUNDARY | AFFECTED_AREA | VISIT | VISIT_SYMPTOM | REVIEW_REQUEST | REVIEW_REQUEST_RESPONSE | TREATMENT | TREATMENT_FOLLOWUP",
  "entityId": "immutable-uuid-v7",
  "operation": "CREATE | UPDATE | RESPOND",
  "installationId": "uuid-v4",
  "payloadJson": "{ ...serialized canonical domain payload... }",
  "sentAtEpochMs": 1734950000000
}
```
- **Response (`SyncPushResponseDto`):**
```json
{
  "accepted": true,
  "remoteRef": "optional-server-ref",
  "message": "optional-arabic-status-message"
}
```
- **Status Code Mapping:**
  - `200–299`: نجاح ← يُعلَّم العنصر والسجل المرتبط كـ `UPLOADED`.
  - `409 Conflict`: تعارض ← يُعزَل إلى `CONFLICT` مع سجل في `audit_log` ولا يُعاد رفعه تلقائياً ولا يُكتَب فوق البيانات بصمت.
  - `408, 429, 5xx`: خطأ مؤقت ← `FAILED` وتُعاد المحاولة بتأخير أسي (حتى 5 محاولات تلقائية).
  - بقية `4xx`: خطأ دائم ← `FAILED` مع إيقاف الإعادة التلقائية بانتظار المراجعة اليدوية.

---

## 2. رفع الصور والمرفقات الثنائية (Binary Media Upload)

- **Endpoint:** `POST /api/v1/field/media/upload`
- **Headers:**
  - `Content-Type: image/jpeg` (أو MIME المرفق)
  - `Accept: application/json`
  - `Idempotency-Key: <queueId>`
  - `X-Installation-Id: <installationId>`
  - `X-Entity-Type: VISIT_PHOTO | ATTACHMENT | FOLLOWUP_PHOTO`
  - `X-Entity-Id: <photoId|attachmentId>`
  - `X-Content-SHA256: <hex-sha256>`
- **Body:** بايتات الصورة المضغوطة (مع الرجوع إلى الأصلية محلياً إن لم تتوفر مضغوطة).
- **ملاحظة سلامة البيانات:** لا يحذف التطبيق الصورة الأصلية المحلية أبداً بعد بدء أو اكتمال الرفع.
- **Response:** نفس بنية `SyncPushResponseDto` متضمناً `remoteRef`.

---

## 3. جلب تحديثات الخبير للقراءة فقط (Read-Only Expert Pull)

- **Endpoint:** `GET /api/v1/field/reviews/pull?installationId=<uuid-v4>&since=<epochMsOptional>`
- **Headers:**
  - `Accept: application/json`
  - `X-Installation-Id: <installationId>`
- **Response (`ServerPullResponseDto`):**
```json
{
  "serverTimeEpochMs": 1734950000000,
  "diagnoses": [
    {
      "diagnosisId": "uuid",
      "farmId": "uuid",
      "visitId": "uuid",
      "diagnosisStatus": "UNEXAMINED | SUSPECTED | CONFIRMED | NO_CONFIRMED_DISEASE | INSUFFICIENT_DATA",
      "diseaseOrStressName": "nullable",
      "conditionCategory": "DISEASE | PEST | NUTRIENT_DEFICIENCY | WATER_STRESS | ENVIRONMENTAL_STRESS | OTHER | UNKNOWN",
      "expertName": "nullable",
      "expertExaminedAtEpochMs": null,
      "diagnosisConfirmedAtEpochMs": null,
      "diagnosisMethod": "IMAGE_AND_FIELD_REVIEW | FIELD_INSPECTION | LAB_ANALYSIS | OTHER | UNKNOWN",
      "confidenceLevel": "HIGH | MEDIUM | LOW | UNKNOWN",
      "expertNotes": "nullable",
      "installationId": "server",
      "createdAtEpochMs": 1734950000000,
      "updatedAtEpochMs": 1734950000000,
      "createdBy": "expert",
      "updatedBy": "expert"
    }
  ],
  "expertReviews": [],
  "reviewRequests": []
}
```
- **قواعد القبول المحلي:** يُدرج السجل الوارد في SQLite فقط عند وجود `farmId` و`visitId` المرتبطين محلياً، ويُحظر على واجهة المندوب الزراعي تعديل أو تأكيد التشخيصات.
