CREATE OR REPLACE VIEW public.survey_resurvey_report_view AS
WITH base_data AS (
         SELECT s.id AS state_id,
            s.name AS state_name,
            0 AS sort_order,
            count(DISTINCT dist.id) AS total_district,
            COALESCE(sum(d.total_tehsils), 0::bigint) AS total_tehsils,
            COALESCE(sum(d.total_villages), 0::bigint) AS total_villages,
            COALESCE(sum(d.total_rural_revenue_area), 0::double precision) AS total_rural_revenue_area,
            COALESCE(sum(d.area_sanctioned_for_survey), 0::double precision) AS area_sanctioned_for_survey,
            COALESCE(sum(d.villages_drone_flying_completed), 0::bigint) AS villages_drone_flying_completed,
            COALESCE(sum(d.area_drone_flying_completed), 0::double precision) AS area_drone_flying_completed,
            COALESCE(sum(d.villages_map_1_generated), 0::bigint) AS villages_map1_generated,
            COALESCE(sum(d.villages_draft_map_published), 0::bigint) AS villages_draft_map_published,
            COALESCE(sum(d.villages_final_promulgation_done), 0::bigint) AS villages_final_promulgation_done,
            COALESCE(sum(d.villages_survey_not_started), 0::bigint) AS villages_survey_sanction_not_started,
            COALESCE(sum(d.area_survey_not_started), 0::double precision) AS area_survey_sanction_not_started,
                CASE
                    WHEN COALESCE(sum(d.total_villages), 0::bigint) > 0 THEN round(COALESCE(sum(d.villages_final_promulgation_done)::numeric / sum(d.total_villages)::numeric, 0::numeric) * 100::numeric, 2)
                    ELSE 0::numeric
                END AS survey_completed_village_percent,
            COALESCE(sum(d.area_map_1_generated), 0::double precision) AS area_map1_generated,
            COALESCE(sum(d.area_draft_map_published), 0::double precision) AS area_draft_map_published,
            COALESCE(sum(d.area_final_promulgation_done), 0::double precision) AS area_final_promulgation_done
           FROM state s
             LEFT JOIN district dist ON s.id = dist.state_id
             LEFT JOIN district_mis_data_entry d ON dist.id = d.district_id
          GROUP BY s.id, s.name
        )
 SELECT base_data.state_id,
    base_data.state_name,
    base_data.sort_order,
    base_data.total_district,
    base_data.total_tehsils,
    base_data.total_villages,
    base_data.total_rural_revenue_area,
    base_data.area_sanctioned_for_survey,
    base_data.villages_drone_flying_completed,
    base_data.area_drone_flying_completed,
    base_data.villages_map1_generated,
    base_data.villages_draft_map_published,
    base_data.villages_final_promulgation_done,
    base_data.villages_survey_sanction_not_started,
    base_data.area_survey_sanction_not_started,
    base_data.survey_completed_village_percent,
    base_data.area_map1_generated,
    base_data.area_draft_map_published,
    base_data.area_final_promulgation_done
   FROM base_data
UNION ALL
 SELECT 999::bigint AS state_id,
    'Grand Total'::character varying AS state_name,
    1 AS sort_order,
    count(DISTINCT dist.id) AS total_district,
    COALESCE(sum(d.total_tehsils), 0::bigint) AS total_tehsils,
    COALESCE(sum(d.total_villages), 0::bigint) AS total_villages,
    COALESCE(sum(d.total_rural_revenue_area), 0::double precision) AS total_rural_revenue_area,
    COALESCE(sum(d.area_sanctioned_for_survey), 0::double precision) AS area_sanctioned_for_survey,
    COALESCE(sum(d.villages_drone_flying_completed), 0::bigint) AS villages_drone_flying_completed,
    COALESCE(sum(d.area_drone_flying_completed), 0::double precision) AS area_drone_flying_completed,
    COALESCE(sum(d.villages_map_1_generated), 0::bigint) AS villages_map1_generated,
    COALESCE(sum(d.villages_draft_map_published), 0::bigint) AS villages_draft_map_published,
    COALESCE(sum(d.villages_final_promulgation_done), 0::bigint) AS villages_final_promulgation_done,
    COALESCE(sum(d.villages_survey_not_started), 0::bigint) AS villages_survey_sanction_not_started,
    COALESCE(sum(d.area_survey_not_started), 0::double precision) AS area_survey_sanction_not_started,
        CASE
            WHEN COALESCE(sum(d.total_villages), 0::bigint) > 0 THEN round(COALESCE(sum(d.villages_final_promulgation_done)::numeric / sum(d.total_villages)::numeric, 0::numeric) * 100::numeric, 2)
            ELSE 0::numeric
        END AS survey_completed_village_percent,
    COALESCE(sum(d.area_map_1_generated), 0::double precision) AS area_map1_generated,
    COALESCE(sum(d.area_draft_map_published), 0::double precision) AS area_draft_map_published,
    COALESCE(sum(d.area_final_promulgation_done), 0::double precision) AS area_final_promulgation_done
   FROM state s
     LEFT JOIN district dist ON s.id = dist.state_id
     LEFT JOIN district_mis_data_entry d ON dist.id = d.district_id
  ORDER BY 3, 2;

CREATE OR REPLACE VIEW public.district_survey_resurvey_report_view AS
WITH aggregated_dmde AS (
         SELECT district_mis_data_entry.district_id,
            sum(district_mis_data_entry.total_tehsils) AS total_tehsils,
            sum(district_mis_data_entry.total_villages) AS total_villages,
            sum(district_mis_data_entry.total_rural_revenue_area) AS total_rural_revenue_area,
            sum(district_mis_data_entry.area_sanctioned_for_survey) AS area_sanctioned_for_survey,
            sum(district_mis_data_entry.villages_drone_flying_completed) AS villages_drone_flying_completed,
            sum(district_mis_data_entry.area_drone_flying_completed) AS area_drone_flying_completed,
            sum(district_mis_data_entry.villages_map_1_generated) AS villages_map1_generated,
            sum(district_mis_data_entry.villages_draft_map_published) AS villages_draft_map_published,
            sum(district_mis_data_entry.villages_final_promulgation_done) AS villages_final_promulgation_done,
            sum(district_mis_data_entry.villages_survey_not_started) AS villages_survey_sanction_not_started,
            sum(district_mis_data_entry.area_survey_not_started) AS area_survey_sanction_not_started,
            sum(district_mis_data_entry.area_map_1_generated) AS area_map1_generated,
            sum(district_mis_data_entry.area_draft_map_published) AS area_draft_map_published,
            sum(district_mis_data_entry.area_final_promulgation_done) AS area_final_promulgation_done
           FROM district_mis_data_entry
          GROUP BY district_mis_data_entry.district_id
        ), district_data AS (
         SELECT d.id AS district_id,
            d.lgd_code AS district_lgd_code,
            d.name AS district_name,
            s.id AS state_id,
            s.name AS state_name,
            COALESCE(agg_dmde.total_tehsils, 0::bigint) AS total_tehsils,
            COALESCE(agg_dmde.total_villages, 0::bigint) AS total_villages,
            COALESCE(agg_dmde.total_rural_revenue_area, 0::double precision) AS total_rural_revenue_area,
            COALESCE(agg_dmde.area_sanctioned_for_survey, 0::double precision) AS area_sanctioned_for_survey,
            COALESCE(agg_dmde.villages_drone_flying_completed, 0::bigint) AS villages_drone_flying_completed,
            COALESCE(agg_dmde.area_drone_flying_completed, 0::double precision) AS area_drone_flying_completed,
            COALESCE(agg_dmde.villages_map1_generated, 0::bigint) AS villages_map1_generated,
            COALESCE(agg_dmde.villages_draft_map_published, 0::bigint) AS villages_draft_map_published,
            COALESCE(agg_dmde.villages_final_promulgation_done, 0::bigint) AS villages_final_promulgation_done,
            COALESCE(agg_dmde.villages_survey_sanction_not_started, 0::bigint) AS villages_survey_sanction_not_started,
            COALESCE(agg_dmde.area_survey_sanction_not_started, 0::double precision) AS area_survey_sanction_not_started,
                CASE
                    WHEN COALESCE(agg_dmde.total_villages, 0::bigint) > 0 THEN round(COALESCE(agg_dmde.villages_final_promulgation_done, 0::bigint)::numeric / NULLIF(agg_dmde.total_villages, 0)::numeric * 100::numeric, 2)
                    ELSE 0::numeric
                END AS survey_completed_village_percent,
            COALESCE(agg_dmde.area_map1_generated, 0::double precision) AS area_map1_generated,
            COALESCE(agg_dmde.area_draft_map_published, 0::double precision) AS area_draft_map_published,
            COALESCE(agg_dmde.area_final_promulgation_done, 0::double precision) AS area_final_promulgation_done
           FROM district d
             JOIN state s ON d.state_id = s.id
             LEFT JOIN aggregated_dmde agg_dmde ON d.id = agg_dmde.district_id
        )
 SELECT district_data.district_id,
    district_data.district_lgd_code,
    district_data.district_name,
    district_data.state_id,
    district_data.state_name,
    district_data.total_tehsils,
    district_data.total_villages,
    district_data.total_rural_revenue_area,
    district_data.area_sanctioned_for_survey,
    district_data.villages_drone_flying_completed,
    district_data.area_drone_flying_completed,
    district_data.villages_map1_generated,
    district_data.villages_draft_map_published,
    district_data.villages_final_promulgation_done,
    district_data.villages_survey_sanction_not_started,
    district_data.area_survey_sanction_not_started,
    district_data.survey_completed_village_percent,
    district_data.area_map1_generated,
    district_data.area_draft_map_published,
    district_data.area_final_promulgation_done
   FROM district_data
UNION ALL
 SELECT 9999::bigint AS district_id,
    9999 AS district_lgd_code,
    'Grand Total'::character varying AS district_name,
    NULL::bigint AS state_id,
    NULL::character varying AS state_name,
    sum(district_data.total_tehsils) AS total_tehsils,
    sum(district_data.total_villages) AS total_villages,
    sum(district_data.total_rural_revenue_area) AS total_rural_revenue_area,
    sum(district_data.area_sanctioned_for_survey) AS area_sanctioned_for_survey,
    sum(district_data.villages_drone_flying_completed) AS villages_drone_flying_completed,
    sum(district_data.area_drone_flying_completed) AS area_drone_flying_completed,
    sum(district_data.villages_map1_generated) AS villages_map1_generated,
    sum(district_data.villages_draft_map_published) AS villages_draft_map_published,
    sum(district_data.villages_final_promulgation_done) AS villages_final_promulgation_done,
    sum(district_data.villages_survey_sanction_not_started) AS villages_survey_sanction_not_started,
    sum(district_data.area_survey_sanction_not_started) AS area_survey_sanction_not_started,
        CASE
            WHEN sum(district_data.total_villages) > 0::numeric THEN round(sum(district_data.villages_final_promulgation_done) / NULLIF(sum(district_data.total_villages), 0::numeric) * 100::numeric, 2)
            ELSE 0::numeric
        END AS survey_completed_village_percent,
    sum(district_data.area_map1_generated) AS area_map1_generated,
    sum(district_data.area_draft_map_published) AS area_draft_map_published,
    sum(district_data.area_final_promulgation_done) AS area_final_promulgation_done
   FROM district_data
  ORDER BY 5, 3;
