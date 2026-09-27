UPDATE store_settings
SET whatsapp_e164 = regexp_replace(whatsapp_e164, '[^0-9]', '', 'g')
WHERE whatsapp_e164 IS NOT NULL;

UPDATE store_settings
SET whatsapp_e164 = '55' || whatsapp_e164
WHERE whatsapp_e164 IS NOT NULL
  AND whatsapp_e164 !~ '^55'
  AND length(whatsapp_e164) IN (10, 11);
