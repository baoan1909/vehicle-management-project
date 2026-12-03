-- Consolidated migration 28/28: runtime_functions_triggers_and_integrity_checks
-- Reproduces the final schema/reference data of the 169 migrations through 20261128120000.
-- Fresh local installation only; never apply over the old Flyway history.

SET check_function_bodies = true;

--
-- Name: trg_knowledge_chunks_search_vector_unaccent(); Type: FUNCTION; Schema: ai; Owner: -
--

CREATE FUNCTION ai.trg_knowledge_chunks_search_vector_unaccent() RETURNS trigger
    LANGUAGE plpgsql
    AS $$

BEGIN

    NEW.search_vector_unaccent := to_tsvector('simple', ai.immutable_unaccent(

        COALESCE(NEW.title, '') || ' ' || COALESCE(NEW.content, '') || ' ' || COALESCE(NEW.summary, '')));

    RETURN NEW;

END;

$$;

--
-- Name: prevent_ledger_entry_mutation(); Type: FUNCTION; Schema: audit; Owner: -
--

CREATE FUNCTION audit.prevent_ledger_entry_mutation() RETURNS trigger
    LANGUAGE plpgsql
    AS $$

    BEGIN

        RAISE EXCEPTION 'Ledger entries are immutable once posted';

        RETURN NULL;

    END $$;

--
-- Name: audit_catalog_change(); Type: FUNCTION; Schema: catalog; Owner: -
--

CREATE FUNCTION catalog.audit_catalog_change() RETURNS trigger
    LANGUAGE plpgsql
    AS $$

DECLARE

before_data jsonb;

    after_data jsonb := to_jsonb(NEW);

    action_name text;

    current_state text;

BEGIN

    current_state := coalesce(

        after_data ->> 'lifecycle_status',

        after_data ->> 'status'

    );



    IF TG_OP = 'INSERT' THEN

        action_name := 'CATALOG_CREATED';

ELSE

        before_data := to_jsonb(OLD);



        IF before_data = after_data THEN

            RETURN NEW;

END IF;



        action_name := CASE

            WHEN current_state = 'ACTIVE'

                AND current_state IS DISTINCT FROM coalesce(

                    before_data ->> 'lifecycle_status',

                    before_data ->> 'status'

                )

                THEN 'CATALOG_PUBLISHED'



            WHEN current_state = 'INACTIVE'

                AND current_state IS DISTINCT FROM coalesce(

                    before_data ->> 'lifecycle_status',

                    before_data ->> 'status'

                )

                THEN 'CATALOG_DEACTIVATED'



            ELSE 'CATALOG_UPDATED'

END;

END IF;



INSERT INTO audit.audit_logs (

    audit_log_id,

    actor_account_id,

    action,

    target_schema,

    target_table,

    target_id,

    old_data,

    new_data,

    created_at

)

VALUES (

           gen_random_uuid(),

           coalesce(

                   (after_data ->> 'updated_by')::uuid,

                   (after_data ->> 'created_by')::uuid

           ),

           action_name,

           TG_TABLE_SCHEMA,

           TG_TABLE_NAME,

           (after_data ->> TG_ARGV[0])::uuid,

           before_data,

           after_data,

           now()

       );



RETURN NEW;

END;

$$;

--
-- Name: synchronize_catalog_lifecycle(); Type: FUNCTION; Schema: catalog; Owner: -
--

CREATE FUNCTION catalog.synchronize_catalog_lifecycle() RETURNS trigger
    LANGUAGE plpgsql
    AS $$

BEGIN

    IF TG_OP = 'INSERT' THEN

        -- New application writes DRAFT explicitly.

        -- Legacy writers may supply is_active instead.

        IF NEW.lifecycle_status IS NULL THEN

            NEW.lifecycle_status :=

                CASE WHEN NEW.is_active THEN 'ACTIVE' ELSE 'DRAFT' END;

END IF;



        NEW.is_active := NEW.lifecycle_status = 'ACTIVE';

ELSE

        IF NEW.lifecycle_status IS DISTINCT FROM OLD.lifecycle_status THEN

            NEW.is_active := NEW.lifecycle_status = 'ACTIVE';

        ELSIF NEW.is_active IS DISTINCT FROM OLD.is_active THEN

            NEW.lifecycle_status :=

                CASE WHEN NEW.is_active THEN 'ACTIVE' ELSE 'INACTIVE' END;

END IF;

END IF;



RETURN NEW;

END;

$$;

--
-- Name: validate_management_assignment_tenant_role(); Type: FUNCTION; Schema: iam; Owner: -
--

CREATE FUNCTION iam.validate_management_assignment_tenant_role() RETURNS trigger
    LANGUAGE plpgsql
    AS $$

BEGIN

    IF NOT EXISTS (

        SELECT 1

        FROM iam.organization_memberships membership

        JOIN iam.accounts account ON account.account_id = membership.account_id

        JOIN iam.roles role ON role.role_id = account.role_id

        WHERE membership.organization_id = NEW.organization_id

          AND membership.account_id = NEW.manager_account_id

          AND membership.status = 'ACTIVE'

          AND account.status = 'ACTIVE'

          AND role.code = 'PARKING_MANAGER'

          AND role.is_active = true

    ) THEN

        RAISE EXCEPTION 'MANAGER_NOT_ACTIVE_IN_ORGANIZATION' USING ERRCODE = '23514';

    END IF;

    RETURN NEW;

END;

$$;

--
-- Name: check_capacity_allocation_topology(); Type: FUNCTION; Schema: parking; Owner: -
--

CREATE FUNCTION parking.check_capacity_allocation_topology() RETURNS trigger
    LANGUAGE plpgsql
    AS $$

BEGIN

    IF NOT EXISTS (

        SELECT 1

        FROM access_control.subscriptions s

        JOIN people.customer_vehicles cv ON cv.customer_vehicle_id = s.customer_vehicle_id

        JOIN parking.zones z ON z.zone_id = NEW.zone_id

        JOIN parking.zone_vehicle_types zvt

          ON zvt.zone_id = z.zone_id AND zvt.vehicle_type_id = NEW.vehicle_type_id

        WHERE s.subscription_id = NEW.subscription_id

          AND s.parking_lot_id = z.parking_lot_id

          AND cv.vehicle_type_id = NEW.vehicle_type_id

          AND z.tracking_mode = 'CAPACITY'

    ) THEN

        RAISE EXCEPTION 'Capacity allocation subscription, zone and vehicle type are incompatible';

    END IF;

    RETURN NEW;

END;

$$;

--
-- Name: check_layout_item_topology(); Type: FUNCTION; Schema: parking; Owner: -
--

CREATE FUNCTION parking.check_layout_item_topology() RETURNS trigger
    LANGUAGE plpgsql
    AS $$

BEGIN

    IF NEW.parking_space_id IS NOT NULL

        AND NOT EXISTS (

            SELECT 1

            FROM parking.parking_layout_versions lv

            JOIN parking.parking_spaces ps ON ps.parking_space_id = NEW.parking_space_id

            WHERE lv.layout_version_id = NEW.layout_version_id

              AND ps.zone_id = lv.zone_id

        ) THEN

        RAISE EXCEPTION 'Layout item % references a space outside the version zone', NEW.layout_item_id;

    END IF;

    RETURN NEW;

END;

$$;

--
-- Name: check_session_space_topology(); Type: FUNCTION; Schema: parking; Owner: -
--

CREATE FUNCTION parking.check_session_space_topology() RETURNS trigger
    LANGUAGE plpgsql
    AS $$

BEGIN

    IF NEW.parking_space_id IS NOT NULL AND NOT EXISTS (

        SELECT 1

        FROM parking.parking_spaces ps

        JOIN parking.zones z ON z.zone_id = ps.zone_id

        WHERE ps.parking_space_id = NEW.parking_space_id

          AND NEW.parking_lot_id IS NOT NULL

          AND z.parking_lot_id = NEW.parking_lot_id

          AND NEW.zone_id IS NOT NULL

          AND ps.zone_id = NEW.zone_id

    ) THEN

        RAISE EXCEPTION 'Parking session space must belong to the session zone and parking lot';

    END IF;



    IF NEW.subscription_id IS NOT NULL AND NOT EXISTS (

        SELECT 1

        FROM access_control.subscriptions s

        WHERE s.subscription_id = NEW.subscription_id

          AND s.parking_lot_id IS NOT NULL

          AND NEW.parking_lot_id IS NOT NULL

          AND s.parking_lot_id = NEW.parking_lot_id

    ) THEN

        RAISE EXCEPTION 'Parking session subscription must belong to the session parking lot';

    END IF;

    RETURN NEW;

END;

$$;

--
-- Name: check_space_allocation_topology(); Type: FUNCTION; Schema: parking; Owner: -
--

CREATE FUNCTION parking.check_space_allocation_topology() RETURNS trigger
    LANGUAGE plpgsql
    AS $$

BEGIN

    IF NOT EXISTS (

        SELECT 1

        FROM parking.parking_spaces ps

        JOIN parking.zones z ON z.zone_id = ps.zone_id

        JOIN access_control.subscriptions s ON s.subscription_id = NEW.subscription_id

        WHERE ps.parking_space_id = NEW.parking_space_id

          AND s.parking_lot_id IS NOT NULL

          AND s.parking_lot_id = z.parking_lot_id

    ) THEN

        RAISE EXCEPTION 'Allocation space and subscription must belong to the same parking lot';

    END IF;

    RETURN NEW;

END;

$$;

--
-- Name: check_zone_level_topology(); Type: FUNCTION; Schema: parking; Owner: -
--

CREATE FUNCTION parking.check_zone_level_topology() RETURNS trigger
    LANGUAGE plpgsql
    AS $$

BEGIN

    IF NEW.parking_level_id IS NOT NULL

        AND NOT EXISTS (

            SELECT 1 FROM parking.parking_levels pl

            WHERE pl.parking_level_id = NEW.parking_level_id

              AND pl.parking_lot_id = NEW.parking_lot_id

        ) THEN

        RAISE EXCEPTION 'Zone % references level % of another parking lot', NEW.zone_id, NEW.parking_level_id;

    END IF;

    RETURN NEW;

END;

$$;

--
-- Name: prevent_referenced_space_zone_move(); Type: FUNCTION; Schema: parking; Owner: -
--

CREATE FUNCTION parking.prevent_referenced_space_zone_move() RETURNS trigger
    LANGUAGE plpgsql
    AS $$

BEGIN

    IF NEW.zone_id IS DISTINCT FROM OLD.zone_id

       AND (EXISTS (SELECT 1 FROM parking.parking_space_layout_items WHERE parking_space_id = OLD.parking_space_id)

         OR EXISTS (SELECT 1 FROM parking.parking_space_allocations WHERE parking_space_id = OLD.parking_space_id)

         OR EXISTS (SELECT 1 FROM parking.parking_sessions WHERE parking_space_id = OLD.parking_space_id)) THEN

        RAISE EXCEPTION 'Referenced parking space cannot be moved to another zone';

    END IF;

    RETURN NEW;

END;

$$;

--
-- Name: sync_parking_lot_location(); Type: FUNCTION; Schema: parking; Owner: -
--

CREATE FUNCTION parking.sync_parking_lot_location() RETURNS trigger
    LANGUAGE plpgsql
    SET search_path TO 'pg_catalog', 'public'
    AS $$

BEGIN

    IF NEW.latitude IS NULL AND NEW.longitude IS NULL THEN

        NEW.location := NULL;

        RETURN NEW;

    END IF;



    IF NEW.latitude IS NULL OR NEW.longitude IS NULL THEN

        RAISE EXCEPTION USING

            ERRCODE = '23514',

            CONSTRAINT = 'ck_parking_lots_coordinates_pair',

            MESSAGE = 'latitude and longitude must both be present or both be null';

    END IF;



    IF NEW.latitude NOT BETWEEN -90 AND 90 THEN

        RAISE EXCEPTION USING

            ERRCODE = '23514',

            CONSTRAINT = 'ck_parking_lots_latitude_range',

            MESSAGE = 'latitude must be between -90 and 90';

    END IF;



    IF NEW.longitude NOT BETWEEN -180 AND 180 THEN

        RAISE EXCEPTION USING

            ERRCODE = '23514',

            CONSTRAINT = 'ck_parking_lots_longitude_range',

            MESSAGE = 'longitude must be between -180 and 180';

    END IF;



    -- location is always derived from validated numeric values. Any value supplied

    -- directly for location is deliberately ignored.

    NEW.location := public.ST_SetSRID(

            public.ST_MakePoint(NEW.longitude::double precision, NEW.latitude::double precision),

            4326

        )::geography;

    RETURN NEW;

END;

$$;

--
-- Name: validate_active_parking_lot_location(); Type: FUNCTION; Schema: parking; Owner: -
--

CREATE FUNCTION parking.validate_active_parking_lot_location() RETURNS trigger
    LANGUAGE plpgsql
    SET search_path TO 'pg_catalog', 'public', 'parking', 'reference'
    AS $$

DECLARE

    matched_codes varchar[];

BEGIN

    IF NEW.status <> 'ACTIVE' THEN

        RETURN NEW;

    END IF;



    IF NULLIF(btrim(NEW.address_display), '') IS NULL

       OR NEW.latitude IS NULL

       OR NEW.longitude IS NULL

       OR NEW.location IS NULL

       OR NEW.current_ward_code IS NULL

       OR NEW.geocoding_status NOT IN ('RESOLVED', 'MANUAL_CONFIRMED') THEN

        RAISE EXCEPTION USING

            ERRCODE = '23514',

            CONSTRAINT = 'ck_parking_lots_active_address_ready',

            MESSAGE = 'active parking lot requires a verified address and location';

    END IF;



    SELECT array_agg(m.ward_code) INTO matched_codes

    FROM reference.current_ward_codes_for_point(NEW.location) m;



    IF coalesce(array_length(matched_codes, 1), 0) <> 1

       OR matched_codes[1] <> NEW.current_ward_code THEN

        RAISE EXCEPTION USING

            ERRCODE = '23514',

            CONSTRAINT = 'ck_parking_lots_active_location_matches_ward',

            MESSAGE = 'active parking lot location must match exactly one current ward';

    END IF;

    RETURN NEW;

END;

$$;

--
-- Name: validate_employee_lot_assignment_tenant(); Type: FUNCTION; Schema: people; Owner: -
--

CREATE FUNCTION people.validate_employee_lot_assignment_tenant() RETURNS trigger
    LANGUAGE plpgsql
    AS $$

BEGIN

    IF NOT EXISTS (

        SELECT 1

        FROM people.employees employee

        JOIN iam.accounts account ON account.user_profile_id = employee.user_profile_id

        JOIN iam.organization_memberships membership ON membership.account_id = account.account_id

        JOIN iam.roles role ON role.role_id = account.role_id

        WHERE employee.employee_id = NEW.employee_id

          AND membership.organization_id = NEW.organization_id

          AND membership.status = 'ACTIVE'

          AND role.code = 'EMPLOYEE'

    ) THEN

        RAISE EXCEPTION 'EMPLOYEE_NOT_IN_ORGANIZATION' USING ERRCODE = '23514';

    END IF;

    RETURN NEW;

END;

$$;

--
-- Name: set_updated_at(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.set_updated_at() RETURNS trigger
    LANGUAGE plpgsql
    AS $$

BEGIN

    NEW.updated_at = now();

    RETURN NEW;

END;

$$;

--
-- Name: current_ward_codes_for_point(public.geography); Type: FUNCTION; Schema: reference; Owner: -
--

CREATE FUNCTION reference.current_ward_codes_for_point(point_location public.geography) RETURNS TABLE(ward_code character varying)
    LANGUAGE sql STABLE
    SET search_path TO 'pg_catalog', 'public', 'reference'
    AS $$

    SELECT gw.ward_code

    FROM reference.gis_wards gw

    WHERE gw.bbox && point_location::geometry

      AND public.ST_Covers(gw.geom, point_location::geometry)

    ORDER BY gw.ward_code

$$;


SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- Name: COLUMN subscriptions.qr_access_token; Type: COMMENT; Schema: access_control; Owner: -
--

COMMENT ON COLUMN access_control.subscriptions.qr_access_token IS 'Opaque random credential encoded in the customer subscription QR code.';

--
-- Name: COLUMN subscriptions.qr_issued_at; Type: COMMENT; Schema: access_control; Owner: -
--

COMMENT ON COLUMN access_control.subscriptions.qr_issued_at IS 'Time at which the current QR credential was issued.';

--
-- Name: COLUMN subscriptions.qr_revoked_at; Type: COMMENT; Schema: access_control; Owner: -
--

COMMENT ON COLUMN access_control.subscriptions.qr_revoked_at IS 'Time at which the QR credential was revoked; null while usable.';

--
-- Name: COLUMN subscriptions.access_blocked; Type: COMMENT; Schema: access_control; Owner: -
--

COMMENT ON COLUMN access_control.subscriptions.access_blocked IS 'Temporarily disables both QR and physical-card access without ending the subscription lifecycle.';

--
-- Name: COLUMN subscriptions.access_blocked_at; Type: COMMENT; Schema: access_control; Owner: -
--

COMMENT ON COLUMN access_control.subscriptions.access_blocked_at IS 'Time of the latest temporary access block.';

--
-- Name: COLUMN subscriptions.access_restored_at; Type: COMMENT; Schema: access_control; Owner: -
--

COMMENT ON COLUMN access_control.subscriptions.access_restored_at IS 'Time of the latest access restoration.';

--
-- Name: TABLE retired_provider_records; Type: COMMENT; Schema: ai; Owner: -
--

COMMENT ON TABLE ai.retired_provider_records IS 'Read-only historical snapshots of removed local AI data; never used for inference';

--
-- Name: COLUMN vouchers.valid_to; Type: COMMENT; Schema: catalog; Owner: -
--

COMMENT ON COLUMN catalog.vouchers.valid_to IS 'Optional voucher expiration time. NULL means the voucher has no expiration date.';

--
-- Name: COLUMN account_deletion_requests.active_subscription_no_refund_confirmed; Type: COMMENT; Schema: iam; Owner: -
--

COMMENT ON COLUMN iam.account_deletion_requests.active_subscription_no_refund_confirmed IS 'Explicit customer consent to terminate active subscriptions without refund after the deletion grace period.';

--
-- Name: TABLE account_identities; Type: COMMENT; Schema: iam; Owner: -
--

COMMENT ON TABLE iam.account_identities IS 'Immutable external identities owned by local accounts. Password-only accounts intentionally have no row.';

--
-- Name: COLUMN account_identities.provider_subject; Type: COMMENT; Schema: iam; Owner: -
--

COMMENT ON COLUMN iam.account_identities.provider_subject IS 'Stable subject assigned by the external provider; email must never be used as this identifier.';

--
-- Name: COLUMN organizations.address_detail; Type: COMMENT; Schema: iam; Owner: -
--

COMMENT ON COLUMN iam.organizations.address_detail IS 'Street number and name (e.g., 123 Nguyen Van A)';

--
-- Name: COLUMN organizations.ward_code; Type: COMMENT; Schema: iam; Owner: -
--

COMMENT ON COLUMN iam.organizations.ward_code IS 'Ward/commune code (reference.wards for current, reference.legacy_wards for legacy)';

--
-- Name: COLUMN organizations.district_code; Type: COMMENT; Schema: iam; Owner: -
--

COMMENT ON COLUMN iam.organizations.district_code IS 'District code for legacy addresses (reference.legacy_districts), NULL for current addresses';

--
-- Name: COLUMN organizations.address_display; Type: COMMENT; Schema: iam; Owner: -
--

COMMENT ON COLUMN iam.organizations.address_display IS 'Single display address; structured rows also carry province/ward and optional legacy district codes';

--
-- Name: COLUMN organizations.province_code; Type: COMMENT; Schema: iam; Owner: -
--

COMMENT ON COLUMN iam.organizations.province_code IS 'Province/city code from the current or legacy reference hierarchy';

--
-- Name: COLUMN parking_lots.address_display; Type: COMMENT; Schema: parking; Owner: -
--

COMMENT ON COLUMN parking.parking_lots.address_display IS 'Canonical formatted parking-lot address shown by admin and public APIs';

--
-- Name: COLUMN parking_sessions.card_id; Type: COMMENT; Schema: parking; Owner: -
--

COMMENT ON COLUMN parking.parking_sessions.card_id IS 'Physical card used for the session; nullable when a subscription QR credential is used.';

--
-- Name: COLUMN user_profiles.address_detail; Type: COMMENT; Schema: people; Owner: -
--

COMMENT ON COLUMN people.user_profiles.address_detail IS 'Street number and name (e.g., 123 Nguyen Van A)';

--
-- Name: COLUMN user_profiles.ward_code; Type: COMMENT; Schema: people; Owner: -
--

COMMENT ON COLUMN people.user_profiles.ward_code IS 'Ward/commune code (reference.wards for current, reference.legacy_wards for legacy)';

--
-- Name: COLUMN user_profiles.district_code; Type: COMMENT; Schema: people; Owner: -
--

COMMENT ON COLUMN people.user_profiles.district_code IS 'District code for legacy addresses (reference.legacy_districts), NULL for current addresses';

--
-- Name: COLUMN user_profiles.address_display; Type: COMMENT; Schema: people; Owner: -
--

COMMENT ON COLUMN people.user_profiles.address_display IS 'Single display address; structured rows also carry province/ward and optional legacy district codes';

--
-- Name: COLUMN user_profiles.province_code; Type: COMMENT; Schema: people; Owner: -
--

COMMENT ON COLUMN people.user_profiles.province_code IS 'Province/city code from the current or legacy reference hierarchy';

--
-- Name: TABLE gis_wards; Type: COMMENT; Schema: reference; Owner: -
--

COMMENT ON TABLE reference.gis_wards IS 'Ward boundaries from vietnamese-provinces-database v5.2.0 (MIT), https://github.com/thanglequoc/vietnamese-provinces-database';

--
-- Name: TABLE legacy_ward_mappings; Type: COMMENT; Schema: reference; Owner: -
--

COMMENT ON TABLE reference.legacy_ward_mappings IS 'Many-to-many mapping candidates between legacy and current wards; no one-to-one assumption.';

--
-- Name: cards trg_cards_set_updated_at; Type: TRIGGER; Schema: access_control; Owner: -
--

CREATE TRIGGER trg_cards_set_updated_at BEFORE UPDATE ON access_control.cards FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: lost_card_reports trg_lost_card_reports_set_updated_at; Type: TRIGGER; Schema: access_control; Owner: -
--

CREATE TRIGGER trg_lost_card_reports_set_updated_at BEFORE UPDATE ON access_control.lost_card_reports FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: subscription_renewals trg_subscription_renewals_set_updated_at; Type: TRIGGER; Schema: access_control; Owner: -
--

CREATE TRIGGER trg_subscription_renewals_set_updated_at BEFORE UPDATE ON access_control.subscription_renewals FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: subscriptions trg_subscriptions_set_updated_at; Type: TRIGGER; Schema: access_control; Owner: -
--

CREATE TRIGGER trg_subscriptions_set_updated_at BEFORE UPDATE ON access_control.subscriptions FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: ai_model_configurations trg_ai_model_configurations_set_updated_at; Type: TRIGGER; Schema: ai; Owner: -
--

CREATE TRIGGER trg_ai_model_configurations_set_updated_at BEFORE UPDATE ON ai.ai_model_configurations FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: ai_tool_calls trg_ai_tool_calls_set_updated_at; Type: TRIGGER; Schema: ai; Owner: -
--

CREATE TRIGGER trg_ai_tool_calls_set_updated_at BEFORE UPDATE ON ai.ai_tool_calls FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: assistant_jobs trg_assistant_jobs_set_updated_at; Type: TRIGGER; Schema: ai; Owner: -
--

CREATE TRIGGER trg_assistant_jobs_set_updated_at BEFORE UPDATE ON ai.assistant_jobs FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: knowledge_chunks trg_knowledge_chunks_search_vector_unaccent; Type: TRIGGER; Schema: ai; Owner: -
--

CREATE TRIGGER trg_knowledge_chunks_search_vector_unaccent BEFORE INSERT OR UPDATE OF title, content, summary ON ai.knowledge_chunks FOR EACH ROW EXECUTE FUNCTION ai.trg_knowledge_chunks_search_vector_unaccent();

--
-- Name: knowledge_index_versions trg_knowledge_index_versions_set_updated_at; Type: TRIGGER; Schema: ai; Owner: -
--

CREATE TRIGGER trg_knowledge_index_versions_set_updated_at BEFORE UPDATE ON ai.knowledge_index_versions FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: audit_logs trg_audit_logs_set_updated_at; Type: TRIGGER; Schema: audit; Owner: -
--

CREATE TRIGGER trg_audit_logs_set_updated_at BEFORE UPDATE ON audit.audit_logs FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: invoices trg_invoices_set_updated_at; Type: TRIGGER; Schema: billing; Owner: -
--

CREATE TRIGGER trg_invoices_set_updated_at BEFORE UPDATE ON billing.invoices FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: ledger_entries trg_ledger_entries_immutable; Type: TRIGGER; Schema: billing; Owner: -
--

CREATE TRIGGER trg_ledger_entries_immutable BEFORE DELETE OR UPDATE ON billing.ledger_entries FOR EACH ROW EXECUTE FUNCTION audit.prevent_ledger_entry_mutation();

--
-- Name: voucher_redemptions trg_voucher_redemptions_set_updated_at; Type: TRIGGER; Schema: billing; Owner: -
--

CREATE TRIGGER trg_voucher_redemptions_set_updated_at BEFORE UPDATE ON billing.voucher_redemptions FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: card_types trg_card_types_set_updated_at; Type: TRIGGER; Schema: catalog; Owner: -
--

CREATE TRIGGER trg_card_types_set_updated_at BEFORE UPDATE ON catalog.card_types FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: holiday_calendar trg_holiday_calendar_set_updated_at; Type: TRIGGER; Schema: catalog; Owner: -
--

CREATE TRIGGER trg_holiday_calendar_set_updated_at BEFORE UPDATE ON catalog.holiday_calendar FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: price_plans trg_price_plans_catalog_audit; Type: TRIGGER; Schema: catalog; Owner: -
--

CREATE TRIGGER trg_price_plans_catalog_audit AFTER INSERT OR UPDATE ON catalog.price_plans FOR EACH ROW EXECUTE FUNCTION catalog.audit_catalog_change('price_plan_id');

--
-- Name: price_plans trg_price_plans_lifecycle; Type: TRIGGER; Schema: catalog; Owner: -
--

CREATE TRIGGER trg_price_plans_lifecycle BEFORE INSERT OR UPDATE ON catalog.price_plans FOR EACH ROW EXECUTE FUNCTION catalog.synchronize_catalog_lifecycle();

--
-- Name: price_plans trg_price_plans_set_updated_at; Type: TRIGGER; Schema: catalog; Owner: -
--

CREATE TRIGGER trg_price_plans_set_updated_at BEFORE UPDATE ON catalog.price_plans FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: price_rules trg_price_rules_catalog_audit; Type: TRIGGER; Schema: catalog; Owner: -
--

CREATE TRIGGER trg_price_rules_catalog_audit AFTER INSERT OR UPDATE ON catalog.price_rules FOR EACH ROW EXECUTE FUNCTION catalog.audit_catalog_change('price_rule_id');

--
-- Name: price_rules trg_price_rules_lifecycle; Type: TRIGGER; Schema: catalog; Owner: -
--

CREATE TRIGGER trg_price_rules_lifecycle BEFORE INSERT OR UPDATE ON catalog.price_rules FOR EACH ROW EXECUTE FUNCTION catalog.synchronize_catalog_lifecycle();

--
-- Name: price_rules trg_price_rules_set_updated_at; Type: TRIGGER; Schema: catalog; Owner: -
--

CREATE TRIGGER trg_price_rules_set_updated_at BEFORE UPDATE ON catalog.price_rules FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: ticket_types trg_ticket_types_catalog_audit; Type: TRIGGER; Schema: catalog; Owner: -
--

CREATE TRIGGER trg_ticket_types_catalog_audit AFTER INSERT OR UPDATE ON catalog.ticket_types FOR EACH ROW EXECUTE FUNCTION catalog.audit_catalog_change('ticket_type_id');

--
-- Name: ticket_types trg_ticket_types_set_updated_at; Type: TRIGGER; Schema: catalog; Owner: -
--

CREATE TRIGGER trg_ticket_types_set_updated_at BEFORE UPDATE ON catalog.ticket_types FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: vehicle_types trg_vehicle_types_catalog_audit; Type: TRIGGER; Schema: catalog; Owner: -
--

CREATE TRIGGER trg_vehicle_types_catalog_audit AFTER INSERT OR UPDATE ON catalog.vehicle_types FOR EACH ROW EXECUTE FUNCTION catalog.audit_catalog_change('vehicle_type_id');

--
-- Name: vehicle_types trg_vehicle_types_lifecycle; Type: TRIGGER; Schema: catalog; Owner: -
--

CREATE TRIGGER trg_vehicle_types_lifecycle BEFORE INSERT OR UPDATE ON catalog.vehicle_types FOR EACH ROW EXECUTE FUNCTION catalog.synchronize_catalog_lifecycle();

--
-- Name: vehicle_types trg_vehicle_types_set_updated_at; Type: TRIGGER; Schema: catalog; Owner: -
--

CREATE TRIGGER trg_vehicle_types_set_updated_at BEFORE UPDATE ON catalog.vehicle_types FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: vouchers trg_vouchers_set_updated_at; Type: TRIGGER; Schema: catalog; Owner: -
--

CREATE TRIGGER trg_vouchers_set_updated_at BEFORE UPDATE ON catalog.vouchers FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: devices trg_devices_set_updated_at; Type: TRIGGER; Schema: hardware; Owner: -
--

CREATE TRIGGER trg_devices_set_updated_at BEFORE UPDATE ON hardware.devices FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: accounts trg_accounts_set_updated_at; Type: TRIGGER; Schema: iam; Owner: -
--

CREATE TRIGGER trg_accounts_set_updated_at BEFORE UPDATE ON iam.accounts FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: permissions trg_permissions_set_updated_at; Type: TRIGGER; Schema: iam; Owner: -
--

CREATE TRIGGER trg_permissions_set_updated_at BEFORE UPDATE ON iam.permissions FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: roles trg_roles_set_updated_at; Type: TRIGGER; Schema: iam; Owner: -
--

CREATE TRIGGER trg_roles_set_updated_at BEFORE UPDATE ON iam.roles FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: parking_lot_management_assignments trg_validate_management_assignment_tenant_role; Type: TRIGGER; Schema: iam; Owner: -
--

CREATE TRIGGER trg_validate_management_assignment_tenant_role BEFORE INSERT OR UPDATE OF organization_id, manager_account_id, status ON iam.parking_lot_management_assignments FOR EACH ROW WHEN (((new.status)::text = ANY ((ARRAY['PENDING_ACCEPTANCE'::character varying, 'ACTIVE'::character varying])::text[]))) EXECUTE FUNCTION iam.validate_management_assignment_tenant_role();

--
-- Name: notifications trg_notifications_set_updated_at; Type: TRIGGER; Schema: notification; Owner: -
--

CREATE TRIGGER trg_notifications_set_updated_at BEFORE UPDATE ON notification.notifications FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: approval_requests trg_approval_requests_set_updated_at; Type: TRIGGER; Schema: operations; Owner: -
--

CREATE TRIGGER trg_approval_requests_set_updated_at BEFORE UPDATE ON operations.approval_requests FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: chat_conversation_members trg_chat_conversation_members_set_updated_at; Type: TRIGGER; Schema: operations; Owner: -
--

CREATE TRIGGER trg_chat_conversation_members_set_updated_at BEFORE UPDATE ON operations.chat_conversation_members FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: chat_conversations trg_chat_conversations_set_updated_at; Type: TRIGGER; Schema: operations; Owner: -
--

CREATE TRIGGER trg_chat_conversations_set_updated_at BEFORE UPDATE ON operations.chat_conversations FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: chat_message_attachments trg_chat_message_attachments_set_updated_at; Type: TRIGGER; Schema: operations; Owner: -
--

CREATE TRIGGER trg_chat_message_attachments_set_updated_at BEFORE UPDATE ON operations.chat_message_attachments FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: chat_messages trg_chat_messages_set_updated_at; Type: TRIGGER; Schema: operations; Owner: -
--

CREATE TRIGGER trg_chat_messages_set_updated_at BEFORE UPDATE ON operations.chat_messages FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: shifts trg_shifts_set_updated_at; Type: TRIGGER; Schema: operations; Owner: -
--

CREATE TRIGGER trg_shifts_set_updated_at BEFORE UPDATE ON operations.shifts FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: support_ticket_conversation_links trg_support_ticket_conversation_links_set_updated_at; Type: TRIGGER; Schema: operations; Owner: -
--

CREATE TRIGGER trg_support_ticket_conversation_links_set_updated_at BEFORE UPDATE ON operations.support_ticket_conversation_links FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: support_ticket_events trg_support_ticket_events_set_updated_at; Type: TRIGGER; Schema: operations; Owner: -
--

CREATE TRIGGER trg_support_ticket_events_set_updated_at BEFORE UPDATE ON operations.support_ticket_events FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: support_tickets trg_support_tickets_set_updated_at; Type: TRIGGER; Schema: operations; Owner: -
--

CREATE TRIGGER trg_support_tickets_set_updated_at BEFORE UPDATE ON operations.support_tickets FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: subscription_capacity_allocations trg_capacity_allocations_check_topology; Type: TRIGGER; Schema: parking; Owner: -
--

CREATE TRIGGER trg_capacity_allocations_check_topology BEFORE INSERT OR UPDATE OF subscription_id, zone_id, vehicle_type_id ON parking.subscription_capacity_allocations FOR EACH ROW EXECUTE FUNCTION parking.check_capacity_allocation_topology();

--
-- Name: check_in_space_holds trg_check_in_space_holds_set_updated_at; Type: TRIGGER; Schema: parking; Owner: -
--

CREATE TRIGGER trg_check_in_space_holds_set_updated_at BEFORE UPDATE ON parking.check_in_space_holds FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: lanes trg_lanes_set_updated_at; Type: TRIGGER; Schema: parking; Owner: -
--

CREATE TRIGGER trg_lanes_set_updated_at BEFORE UPDATE ON parking.lanes FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: parking_space_layout_items trg_layout_items_check_topology; Type: TRIGGER; Schema: parking; Owner: -
--

CREATE TRIGGER trg_layout_items_check_topology BEFORE INSERT OR UPDATE OF layout_version_id, parking_space_id ON parking.parking_space_layout_items FOR EACH ROW EXECUTE FUNCTION parking.check_layout_item_topology();

--
-- Name: parking_events trg_parking_events_set_updated_at; Type: TRIGGER; Schema: parking; Owner: -
--

CREATE TRIGGER trg_parking_events_set_updated_at BEFORE UPDATE ON parking.parking_events FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: parking_layout_elements trg_parking_layout_elements_set_updated_at; Type: TRIGGER; Schema: parking; Owner: -
--

CREATE TRIGGER trg_parking_layout_elements_set_updated_at BEFORE UPDATE ON parking.parking_layout_elements FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: parking_layout_versions trg_parking_layout_versions_set_updated_at; Type: TRIGGER; Schema: parking; Owner: -
--

CREATE TRIGGER trg_parking_layout_versions_set_updated_at BEFORE UPDATE ON parking.parking_layout_versions FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: parking_levels trg_parking_levels_set_updated_at; Type: TRIGGER; Schema: parking; Owner: -
--

CREATE TRIGGER trg_parking_levels_set_updated_at BEFORE UPDATE ON parking.parking_levels FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: parking_lots trg_parking_lots_set_updated_at; Type: TRIGGER; Schema: parking; Owner: -
--

CREATE TRIGGER trg_parking_lots_set_updated_at BEFORE UPDATE ON parking.parking_lots FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: parking_lots trg_parking_lots_sync_location; Type: TRIGGER; Schema: parking; Owner: -
--

CREATE TRIGGER trg_parking_lots_sync_location BEFORE INSERT OR UPDATE OF latitude, longitude, location ON parking.parking_lots FOR EACH ROW EXECUTE FUNCTION parking.sync_parking_lot_location();

--
-- Name: parking_lots trg_parking_lots_validate_active_location; Type: TRIGGER; Schema: parking; Owner: -
--

CREATE TRIGGER trg_parking_lots_validate_active_location BEFORE INSERT OR UPDATE OF status, address_display, latitude, longitude, location, current_ward_code, geocoding_status ON parking.parking_lots FOR EACH ROW EXECUTE FUNCTION parking.validate_active_parking_lot_location();

--
-- Name: parking_sessions trg_parking_sessions_check_space_topology; Type: TRIGGER; Schema: parking; Owner: -
--

CREATE TRIGGER trg_parking_sessions_check_space_topology BEFORE INSERT OR UPDATE OF parking_space_id, subscription_id, zone_id, parking_lot_id ON parking.parking_sessions FOR EACH ROW EXECUTE FUNCTION parking.check_session_space_topology();

--
-- Name: parking_sessions trg_parking_sessions_set_updated_at; Type: TRIGGER; Schema: parking; Owner: -
--

CREATE TRIGGER trg_parking_sessions_set_updated_at BEFORE UPDATE ON parking.parking_sessions FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: parking_space_allocations trg_parking_space_allocations_set_updated_at; Type: TRIGGER; Schema: parking; Owner: -
--

CREATE TRIGGER trg_parking_space_allocations_set_updated_at BEFORE UPDATE ON parking.parking_space_allocations FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: parking_space_layout_items trg_parking_space_layout_items_set_updated_at; Type: TRIGGER; Schema: parking; Owner: -
--

CREATE TRIGGER trg_parking_space_layout_items_set_updated_at BEFORE UPDATE ON parking.parking_space_layout_items FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: parking_spaces trg_parking_spaces_prevent_referenced_zone_move; Type: TRIGGER; Schema: parking; Owner: -
--

CREATE TRIGGER trg_parking_spaces_prevent_referenced_zone_move BEFORE UPDATE OF zone_id ON parking.parking_spaces FOR EACH ROW EXECUTE FUNCTION parking.prevent_referenced_space_zone_move();

--
-- Name: parking_spaces trg_parking_spaces_set_updated_at; Type: TRIGGER; Schema: parking; Owner: -
--

CREATE TRIGGER trg_parking_spaces_set_updated_at BEFORE UPDATE ON parking.parking_spaces FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: parking_space_allocations trg_space_allocations_check_topology; Type: TRIGGER; Schema: parking; Owner: -
--

CREATE TRIGGER trg_space_allocations_check_topology BEFORE INSERT OR UPDATE OF parking_space_id, subscription_id ON parking.parking_space_allocations FOR EACH ROW EXECUTE FUNCTION parking.check_space_allocation_topology();

--
-- Name: subscription_capacity_allocations trg_subscription_capacity_allocations_set_updated_at; Type: TRIGGER; Schema: parking; Owner: -
--

CREATE TRIGGER trg_subscription_capacity_allocations_set_updated_at BEFORE UPDATE ON parking.subscription_capacity_allocations FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: zones trg_zones_check_level_topology; Type: TRIGGER; Schema: parking; Owner: -
--

CREATE TRIGGER trg_zones_check_level_topology BEFORE INSERT OR UPDATE OF parking_level_id, parking_lot_id ON parking.zones FOR EACH ROW EXECUTE FUNCTION parking.check_zone_level_topology();

--
-- Name: zones trg_zones_set_updated_at; Type: TRIGGER; Schema: parking; Owner: -
--

CREATE TRIGGER trg_zones_set_updated_at BEFORE UPDATE ON parking.zones FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: customer_favorite_parking_lots trg_customer_favorite_parking_lots_set_updated_at; Type: TRIGGER; Schema: people; Owner: -
--

CREATE TRIGGER trg_customer_favorite_parking_lots_set_updated_at BEFORE UPDATE ON people.customer_favorite_parking_lots FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: customer_vehicles trg_customer_vehicles_set_updated_at; Type: TRIGGER; Schema: people; Owner: -
--

CREATE TRIGGER trg_customer_vehicles_set_updated_at BEFORE UPDATE ON people.customer_vehicles FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: customers trg_customers_set_updated_at; Type: TRIGGER; Schema: people; Owner: -
--

CREATE TRIGGER trg_customers_set_updated_at BEFORE UPDATE ON people.customers FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: employees trg_employees_set_updated_at; Type: TRIGGER; Schema: people; Owner: -
--

CREATE TRIGGER trg_employees_set_updated_at BEFORE UPDATE ON people.employees FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: user_profile_avatars trg_user_profile_avatars_set_updated_at; Type: TRIGGER; Schema: people; Owner: -
--

CREATE TRIGGER trg_user_profile_avatars_set_updated_at BEFORE UPDATE ON people.user_profile_avatars FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: user_profiles trg_user_profiles_set_updated_at; Type: TRIGGER; Schema: people; Owner: -
--

CREATE TRIGGER trg_user_profiles_set_updated_at BEFORE UPDATE ON people.user_profiles FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

--
-- Name: employee_parking_lot_assignments trg_validate_employee_lot_assignment_tenant; Type: TRIGGER; Schema: people; Owner: -
--

CREATE TRIGGER trg_validate_employee_lot_assignment_tenant BEFORE INSERT OR UPDATE OF organization_id, employee_id, status ON people.employee_parking_lot_assignments FOR EACH ROW WHEN (((new.status)::text = ANY ((ARRAY['SCHEDULED'::character varying, 'ACTIVE'::character varying])::text[]))) EXECUTE FUNCTION people.validate_employee_lot_assignment_tenant();

-- Fail the fresh installation if reference data was lost during consolidation.
DO $integrity$
BEGIN
    IF (SELECT count(*) FROM ai.ai_model_configurations) <> 2 THEN
        RAISE EXCEPTION 'Unexpected reference count for ai.ai_model_configurations: expected 2';
    END IF;
    IF (SELECT count(*) FROM ai.knowledge_chunks) <> 3 THEN
        RAISE EXCEPTION 'Unexpected reference count for ai.knowledge_chunks: expected 3';
    END IF;
    IF (SELECT count(*) FROM ai.knowledge_documents) <> 1 THEN
        RAISE EXCEPTION 'Unexpected reference count for ai.knowledge_documents: expected 1';
    END IF;
    IF (SELECT count(*) FROM ai.knowledge_sources) <> 1 THEN
        RAISE EXCEPTION 'Unexpected reference count for ai.knowledge_sources: expected 1';
    END IF;
    IF (SELECT count(*) FROM ai.retired_provider_records) <> 1 THEN
        RAISE EXCEPTION 'Unexpected reference count for ai.retired_provider_records: expected 1';
    END IF;
    IF (SELECT count(*) FROM billing.ledger_accounts) <> 9 THEN
        RAISE EXCEPTION 'Unexpected reference count for billing.ledger_accounts: expected 9';
    END IF;
    IF (SELECT count(*) FROM billing.platform_fee_configuration) <> 1 THEN
        RAISE EXCEPTION 'Unexpected reference count for billing.platform_fee_configuration: expected 1';
    END IF;
    IF (SELECT count(*) FROM catalog.card_types) <> 2 THEN
        RAISE EXCEPTION 'Unexpected reference count for catalog.card_types: expected 2';
    END IF;
    IF (SELECT count(*) FROM catalog.price_plans) <> 2 THEN
        RAISE EXCEPTION 'Unexpected reference count for catalog.price_plans: expected 2';
    END IF;
    IF (SELECT count(*) FROM catalog.price_rules) <> 30 THEN
        RAISE EXCEPTION 'Unexpected reference count for catalog.price_rules: expected 30';
    END IF;
    IF (SELECT count(*) FROM catalog.ticket_types) <> 5 THEN
        RAISE EXCEPTION 'Unexpected reference count for catalog.ticket_types: expected 5';
    END IF;
    IF (SELECT count(*) FROM catalog.vehicle_types) <> 5 THEN
        RAISE EXCEPTION 'Unexpected reference count for catalog.vehicle_types: expected 5';
    END IF;
    IF (SELECT count(*) FROM iam.accounts) <> 2 THEN
        RAISE EXCEPTION 'Unexpected reference count for iam.accounts: expected 2';
    END IF;
    IF (SELECT count(*) FROM iam.organizations) <> 1 THEN
        RAISE EXCEPTION 'Unexpected reference count for iam.organizations: expected 1';
    END IF;
    IF (SELECT count(*) FROM iam.permission_actions) <> 77 THEN
        RAISE EXCEPTION 'Unexpected reference count for iam.permission_actions: expected 77';
    END IF;
    IF (SELECT count(*) FROM iam.permission_modules) <> 52 THEN
        RAISE EXCEPTION 'Unexpected reference count for iam.permission_modules: expected 52';
    END IF;
    IF (SELECT count(*) FROM iam.permission_scopes) <> 11 THEN
        RAISE EXCEPTION 'Unexpected reference count for iam.permission_scopes: expected 11';
    END IF;
    IF (SELECT count(*) FROM iam.permissions) <> 252 THEN
        RAISE EXCEPTION 'Unexpected reference count for iam.permissions: expected 252';
    END IF;
    IF (SELECT count(*) FROM iam.role_permissions) <> 514 THEN
        RAISE EXCEPTION 'Unexpected reference count for iam.role_permissions: expected 514';
    END IF;
    IF (SELECT count(*) FROM iam.roles) <> 6 THEN
        RAISE EXCEPTION 'Unexpected reference count for iam.roles: expected 6';
    END IF;
    IF (SELECT count(*) FROM notification.user_guide_audiences) <> 75 THEN
        RAISE EXCEPTION 'Unexpected reference count for notification.user_guide_audiences: expected 75';
    END IF;
    IF (SELECT count(*) FROM notification.user_guide_features) <> 9 THEN
        RAISE EXCEPTION 'Unexpected reference count for notification.user_guide_features: expected 9';
    END IF;
    IF (SELECT count(*) FROM notification.user_guide_journey_step_configs) <> 36 THEN
        RAISE EXCEPTION 'Unexpected reference count for notification.user_guide_journey_step_configs: expected 36';
    END IF;
    IF (SELECT count(*) FROM notification.user_guide_steps) <> 304 THEN
        RAISE EXCEPTION 'Unexpected reference count for notification.user_guide_steps: expected 304';
    END IF;
    IF (SELECT count(*) FROM notification.user_guide_versions) <> 51 THEN
        RAISE EXCEPTION 'Unexpected reference count for notification.user_guide_versions: expected 51';
    END IF;
    IF (SELECT count(*) FROM notification.user_guides) <> 49 THEN
        RAISE EXCEPTION 'Unexpected reference count for notification.user_guides: expected 49';
    END IF;
    IF (SELECT count(*) FROM operations.avatar_approval_policies) <> 1 THEN
        RAISE EXCEPTION 'Unexpected reference count for operations.avatar_approval_policies: expected 1';
    END IF;
    IF (SELECT count(*) FROM operations.onboarding_approval_policies) <> 2 THEN
        RAISE EXCEPTION 'Unexpected reference count for operations.onboarding_approval_policies: expected 2';
    END IF;
    IF (SELECT count(*) FROM operations.support_ticket_categories) <> 41 THEN
        RAISE EXCEPTION 'Unexpected reference count for operations.support_ticket_categories: expected 41';
    END IF;
    IF (SELECT count(*) FROM operations.support_ticket_category_permissions) <> 41 THEN
        RAISE EXCEPTION 'Unexpected reference count for operations.support_ticket_category_permissions: expected 41';
    END IF;
    IF (SELECT count(*) FROM people.user_profiles) <> 1 THEN
        RAISE EXCEPTION 'Unexpected reference count for people.user_profiles: expected 1';
    END IF;
    IF (SELECT count(*) FROM reference.administrative_dataset_metadata) <> 1 THEN
        RAISE EXCEPTION 'Unexpected reference count for reference.administrative_dataset_metadata: expected 1';
    END IF;
    IF (SELECT count(*) FROM reference.administrative_units) <> 5 THEN
        RAISE EXCEPTION 'Unexpected reference count for reference.administrative_units: expected 5';
    END IF;
    IF (SELECT count(*) FROM reference.gis_dataset_metadata) <> 1 THEN
        RAISE EXCEPTION 'Unexpected reference count for reference.gis_dataset_metadata: expected 1';
    END IF;
    IF (SELECT count(*) FROM reference.gis_wards) <> 3321 THEN
        RAISE EXCEPTION 'Unexpected reference count for reference.gis_wards: expected 3321';
    END IF;
    IF (SELECT count(*) FROM reference.legacy_dataset_metadata) <> 1 THEN
        RAISE EXCEPTION 'Unexpected reference count for reference.legacy_dataset_metadata: expected 1';
    END IF;
    IF (SELECT count(*) FROM reference.legacy_districts) <> 696 THEN
        RAISE EXCEPTION 'Unexpected reference count for reference.legacy_districts: expected 696';
    END IF;
    IF (SELECT count(*) FROM reference.legacy_provinces) <> 63 THEN
        RAISE EXCEPTION 'Unexpected reference count for reference.legacy_provinces: expected 63';
    END IF;
    IF (SELECT count(*) FROM reference.legacy_wards) <> 10035 THEN
        RAISE EXCEPTION 'Unexpected reference count for reference.legacy_wards: expected 10035';
    END IF;
    IF (SELECT count(*) FROM reference.provinces) <> 34 THEN
        RAISE EXCEPTION 'Unexpected reference count for reference.provinces: expected 34';
    END IF;
    IF (SELECT count(*) FROM reference.wards) <> 3321 THEN
        RAISE EXCEPTION 'Unexpected reference count for reference.wards: expected 3321';
    END IF;
    IF EXISTS (SELECT 1 FROM iam.permissions WHERE btrim(name) = '' OR name = permission_code OR name ~ '^[A-Z][A-Z0-9_]+$') THEN
        RAISE EXCEPTION 'Permission display names must be human-readable';
    END IF;
    IF EXISTS (SELECT 1 FROM reference.gis_wards WHERE public.ST_SRID(geom) <> 4326 OR public.ST_IsEmpty(geom) OR NOT public.ST_IsValid(geom)) THEN
        RAISE EXCEPTION 'Invalid ward geometry';
    END IF;
END
$integrity$;
