import i18n from "../../../i18n";

const getLocale = () => (i18n.language === "en" ? "en-US" : "vi-VN");

export const formatVnd = (amount: number): string => {
  const formatted = new Intl.NumberFormat(getLocale()).format(amount);
  return i18n.language === "en" ? `${formatted} VND` : `${formatted} ₫`;
};

export const formatDate = (value: string): string =>
  value
    ? new Intl.DateTimeFormat(getLocale()).format(
        new Date(`${value.slice(0, 10)}T00:00:00`),
      )
    : "—";
