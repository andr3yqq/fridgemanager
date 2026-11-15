-- Baseline: the schema Hibernate produced under ddl-auto=update, captured unchanged.
-- Databases created before Flyway was introduced are baselined at this version
-- (spring.flyway.baseline-on-migrate) and skip this script.
-- JaVers audit tables (jv_*) are created and owned by JaVers itself.

CREATE TABLE app_user (
    user_id bigint NOT NULL,
    account_non_locked boolean NOT NULL,
    email character varying(255) NOT NULL,
    enabled boolean NOT NULL,
    password character varying(255) NOT NULL,
    role character varying(255) NOT NULL,
    username character varying(255) NOT NULL,
    fridge_id bigint,
    CONSTRAINT app_user_role_check CHECK (((role)::text = ANY ((ARRAY['USER'::character varying, 'ADMIN'::character varying])::text[])))
);

CREATE SEQUENCE app_user_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE fridge_invites (
    id bigint NOT NULL,
    status smallint,
    fridge_id bigint,
    invited_user_id bigint,
    user_id bigint,
    CONSTRAINT fridge_invites_status_check CHECK (((status >= 0) AND (status <= 2)))
);

CREATE SEQUENCE fridge_invites_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE fridge_user_log (
    id bigint NOT NULL,
    action character varying(255),
    details jsonb,
    entity_id bigint,
    entity_name character varying(255),
    entity_type character varying(255),
    "timestamp" timestamp(6) with time zone,
    fridge_id bigint NOT NULL,
    user_id bigint NOT NULL,
    CONSTRAINT fridge_user_log_action_check CHECK (((action)::text = ANY ((ARRAY['ITEM_CREATED'::character varying, 'ITEM_UPDATED'::character varying, 'ITEM_DELETED'::character varying, 'FRIDGE_UPDATED'::character varying, 'USER_JOINED'::character varying, 'USER_LEFT'::character varying, 'USER_UPDATED'::character varying, 'USER_INVITED'::character varying, 'GROCERY_LIST_CREATED'::character varying, 'GROCERY_LIST_UPDATED'::character varying, 'GROCERY_LIST_DELETED'::character varying, 'GROCERY_ITEM_CREATED'::character varying, 'GROCERY_ITEM_UPDATED'::character varying, 'GROCERY_ITEM_DELETED'::character varying, 'GROCERY_ITEM_PURCHASED'::character varying])::text[]))),
    CONSTRAINT fridge_user_log_entity_type_check CHECK (((entity_type)::text = ANY ((ARRAY['USER'::character varying, 'FRIDGE'::character varying, 'FRIDGE_ITEM'::character varying, 'GROCERY_ITEM'::character varying, 'GROCERY_LIST'::character varying])::text[])))
);

CREATE SEQUENCE fridge_user_log_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE fridges (
    fridge_id bigint NOT NULL,
    name character varying(255),
    owner_id bigint
);

CREATE SEQUENCE fridges_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE grocery_item (
    id bigint NOT NULL,
    category character varying(255),
    description character varying(255),
    name character varying(255),
    purchased boolean NOT NULL,
    quantity integer,
    grocery_list_id bigint
);

CREATE SEQUENCE grocery_item_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE grocery_list (
    id bigint NOT NULL,
    created_at timestamp(6) without time zone,
    description character varying(255),
    name character varying(255),
    fridge_id bigint,
    user_id bigint
);

CREATE SEQUENCE grocery_list_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE item_record (
    id bigint NOT NULL,
    buying_date date,
    category character varying(255),
    description character varying(255),
    expiration_date date,
    name character varying(255),
    price double precision,
    quantity integer,
    fridge_id bigint
);

CREATE SEQUENCE item_record_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER TABLE app_user
    ADD CONSTRAINT app_user_pkey PRIMARY KEY (user_id);

ALTER TABLE fridge_invites
    ADD CONSTRAINT fridge_invites_pkey PRIMARY KEY (id);

ALTER TABLE fridge_user_log
    ADD CONSTRAINT fridge_user_log_pkey PRIMARY KEY (id);

ALTER TABLE fridges
    ADD CONSTRAINT fridges_pkey PRIMARY KEY (fridge_id);

ALTER TABLE grocery_item
    ADD CONSTRAINT grocery_item_pkey PRIMARY KEY (id);

ALTER TABLE grocery_list
    ADD CONSTRAINT grocery_list_pkey PRIMARY KEY (id);

ALTER TABLE item_record
    ADD CONSTRAINT item_record_pkey PRIMARY KEY (id);

ALTER TABLE app_user
    ADD CONSTRAINT uk1j9d9a06i600gd43uu3km82jw UNIQUE (email);

ALTER TABLE app_user
    ADD CONSTRAINT uk3k4cplvh82srueuttfkwnylq0 UNIQUE (username);

ALTER TABLE fridge_invites
    ADD CONSTRAINT fk2q65jjl87m56en7lxyr2suc4i FOREIGN KEY (user_id) REFERENCES app_user(user_id);

ALTER TABLE fridge_invites
    ADD CONSTRAINT fk4lfjqy8qqkel9k9bih275ocvm FOREIGN KEY (invited_user_id) REFERENCES app_user(user_id);

ALTER TABLE grocery_list
    ADD CONSTRAINT fk4rte8gxn3uhv7m3ijscqrtoq4 FOREIGN KEY (fridge_id) REFERENCES fridges(fridge_id);

ALTER TABLE grocery_list
    ADD CONSTRAINT fk6fct5mea3owhye8dnmng012qg FOREIGN KEY (user_id) REFERENCES app_user(user_id);

ALTER TABLE fridge_invites
    ADD CONSTRAINT fke9p8otojlouj3hprghdyfxxao FOREIGN KEY (fridge_id) REFERENCES fridges(fridge_id);

ALTER TABLE grocery_item
    ADD CONSTRAINT fkf6bc3g3y0u08sg5lsku5yrtit FOREIGN KEY (grocery_list_id) REFERENCES grocery_list(id);

ALTER TABLE fridge_user_log
    ADD CONSTRAINT fkg84iup6k4ojy5v3y86xwq0vf4 FOREIGN KEY (fridge_id) REFERENCES fridges(fridge_id);

ALTER TABLE fridges
    ADD CONSTRAINT fklqpebwjoijf1w1l965usu1kea FOREIGN KEY (owner_id) REFERENCES app_user(user_id);

ALTER TABLE item_record
    ADD CONSTRAINT fkmg2rsko0jksq35urdrfrllyhj FOREIGN KEY (fridge_id) REFERENCES fridges(fridge_id);

ALTER TABLE app_user
    ADD CONSTRAINT fkpvn1h3v7q5ikol0g3peyb8jy5 FOREIGN KEY (fridge_id) REFERENCES fridges(fridge_id);

ALTER TABLE fridge_user_log
    ADD CONSTRAINT fkpwsqv6349tgpqj2tt95qq7d45 FOREIGN KEY (user_id) REFERENCES app_user(user_id);
