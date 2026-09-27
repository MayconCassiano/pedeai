UPDATE store_settings
SET whatsapp_e164 = regexp_replace(whatsapp_e164, '[^0-9]', '', 'g')
WHERE whatsapp_e164 IS NOT NULL;

UPDATE store_settings
SET whatsapp_e164 = '55' || whatsapp_e164
WHERE whatsapp_e164 IS NOT NULL
  AND whatsapp_e164 !~ '^55'
  AND length(whatsapp_e164) IN (10, 11);

UPDATE store_settings
SET whatsapp_e164 = '558199981042';

UPDATE orders
SET customer_phone = regexp_replace(customer_phone, '[^0-9]', '', 'g')
WHERE customer_phone IS NOT NULL;

UPDATE orders
SET customer_phone = '55' || customer_phone
WHERE customer_phone IS NOT NULL
  AND customer_phone !~ '^55'
  AND length(customer_phone) IN (10, 11);
