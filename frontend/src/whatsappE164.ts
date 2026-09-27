export function whatsappDigits(value: string): string {
  return (value ?? "").replace(/\D/g, "");
}

export function normalizeBrazilWhatsApp(value: string): string {
  const digits = whatsappDigits(value);
  if (!digits.startsWith("55") && (digits.length === 10 || digits.length === 11)) {
    return `55${digits}`;
  }
  return digits;
}

export function isValidBrazilWhatsApp(value: string): boolean {
  const digits = normalizeBrazilWhatsApp(value);
  return digits.startsWith("55") && digits.length >= 12 && digits.length <= 15;
}
