-- توثيق هيكل قاعدة البيانات وترقيات تطبيق قوى العمل (Smart Workforce)
-- الجداول المستخدمة في index.html:
--   public.profiles (id, full_name, username, role, is_owner, manager_id, team, shift, annual_balance, rest_days, active, created_at)
--   public.leave_requests (id, employee_id, leave_type, from_day, to_day, status, created_at)
--   public.permission_requests (id, employee_id, day, perm_type, hours, note, status, created_at)
--   public.shift_overrides (employee_id, day, code)
--   public.evaluations (id, employee_id, month, scores, note, created_by, created_at)
--   public.settings (id, max_on_break)
-- قاعدة خصم الرصيد في الواجهة (used):
--   تُخصم الإجازات المعتمدة من الأنواع: annual (سنوية - أيام عمل)، sick (مرضية - أيام تقويمية)، casual (عارضة - أيام تقويمية).
--   لا تُخصم إجازة training (تدريب) من الرصيد.

-- ترقية: السماح بنوع الإجازة 'training' (تدريب) في جدول leave_requests
-- يعمل تلقائيًا سواء كان العمود CHECK constraint أو PostgreSQL enum
DO $$
DECLARE
  v_type   text;
  v_schema text;
  v_udt    text;
  r        record;
BEGIN
  SELECT data_type, udt_schema, udt_name
    INTO v_type, v_schema, v_udt
  FROM information_schema.columns
  WHERE table_schema = 'public'
    AND table_name   = 'leave_requests'
    AND column_name  = 'leave_type';

  IF v_type = 'USER-DEFINED' THEN
    EXECUTE format('ALTER TYPE %I.%I ADD VALUE IF NOT EXISTS %L', v_schema, v_udt, 'training');
    RAISE NOTICE 'Added training to enum %', v_udt;
    RETURN;
  END IF;

  FOR r IN
    SELECT c.conname
    FROM pg_constraint c
    WHERE c.conrelid = 'public.leave_requests'::regclass
      AND c.contype  = 'c'
      AND pg_get_constraintdef(c.oid) ILIKE '%leave_type%'
  LOOP
    EXECUTE format('ALTER TABLE public.leave_requests DROP CONSTRAINT %I', r.conname);
    RAISE NOTICE 'Dropped old constraint: %', r.conname;
  END LOOP;

  ALTER TABLE public.leave_requests
    ADD CONSTRAINT leave_requests_leave_type_check
    CHECK (leave_type IN ('annual', 'sick', 'casual', 'training'));
  RAISE NOTICE 'Updated CHECK constraint to allow annual, sick, casual, training';
END $$;
