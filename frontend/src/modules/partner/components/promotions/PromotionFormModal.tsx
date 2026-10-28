import { Form, Formik, useFormikContext, type FormikHelpers } from "formik";
import * as Yup from "yup";
import { toast } from "react-toastify";
import LocalOfferOutlined from "@mui/icons-material/LocalOfferOutlined";
import { PromotionFieldError } from "../../services/partnerPromotionApi";
import type { PromotionDto, PromotionRequest, RoomTypeDto, VoucherType } from "../../types/backend.types";
import { addDays, todayIso } from "../../utils/formatters";
import { TextField } from "../onboarding/FormField";
import { inputClassName } from "../onboarding/formStyles";
import { RoomTypeChecklist, WeekdayPicker } from "../shared/BulkPickers";
import Overlay from "../shared/Overlay";
import { conditionsLabel, discountLabel, roomTypesLabel } from "./promotionMeta";

interface PromotionValues {
  name: string;
  code: string;
  type: VoucherType;
  value: string;
  maxDiscount: string;
  minNights: string;
  minOrderAmount: string;
  allRoomTypes: boolean;
  roomTypeIds: number[];
  startDate: string;
  endDate: string;
  weekdays: number[];
  usageLimit: string;
}

const digits = (value?: string) => !value || /^\d+$/.test(value);

const schema = Yup.object({
  name: Yup.string().trim().required("Nhập tên chương trình").min(3, "Tối thiểu 3 ký tự").max(60, "Tối đa 60 ký tự"),
  code: Yup.string().required("Nhập mã voucher").matches(/^[A-Z0-9]{4,20}$/, "4–20 chữ in hoa hoặc số"),
  value: Yup.string().required("Nhập mức giảm").test("value", "Mức giảm không hợp lệ", function test(value) {
    if (!value || !/^\d+$/.test(value)) return false;
    const number = Number(value);
    return this.parent.type === "PERCENT" ? number >= 1 && number <= 90 : number >= 10_000 && number <= 50_000_000;
  }),
  maxDiscount: Yup.string().test("digits", "Chỉ nhập số", digits).test("min", "Tối thiểu 10.000 ₫", (value) => !value || Number(value) >= 10_000),
  minNights: Yup.string().required("Nhập số đêm").test("range", "Từ 1 đến 30 đêm", (value) => !!value && /^\d+$/.test(value) && Number(value) >= 1 && Number(value) <= 30),
  minOrderAmount: Yup.string().test("digits", "Chỉ nhập số", digits),
  startDate: Yup.string().required("Chọn ngày bắt đầu"),
  endDate: Yup.string().required("Chọn ngày kết thúc").test("after", "Phải sau ngày bắt đầu", function test(value) {
    return !value || !this.parent.startDate || value >= this.parent.startDate;
  }).test("future", "Không được ở quá khứ", (value) => !value || value >= todayIso()),
  weekdays: Yup.array().min(1, "Chọn ít nhất một thứ"),
  roomTypeIds: Yup.array().test("rooms", "Chọn ít nhất một hạng phòng", function test(value) {
    return this.parent.allRoomTypes || (value?.length ?? 0) > 0;
  }),
  usageLimit: Yup.string().test("digits", "Chỉ nhập số nguyên ≥ 1", (value) => !value || (/^\d+$/.test(value) && Number(value) >= 1)),
});

const toValues = (promotion: PromotionDto | null): PromotionValues => {
  const today = todayIso();
  return {
    name: promotion?.name ?? "",
    code: promotion?.code ?? "",
    type: promotion?.type ?? "PERCENT",
    value: promotion ? String(promotion.value) : "",
    maxDiscount: promotion?.maxDiscount ? String(promotion.maxDiscount) : "",
    minNights: String(promotion?.minNights ?? 1),
    minOrderAmount: promotion?.minOrderAmount ? String(promotion.minOrderAmount) : "",
    allRoomTypes: !promotion || promotion.roomTypeIds.length === 0,
    roomTypeIds: promotion?.roomTypeIds ?? [],
    startDate: promotion?.startDate ?? today,
    endDate: promotion?.endDate ?? addDays(today, 30),
    weekdays: promotion?.weekdays ?? [1, 2, 3, 4, 5, 6, 7],
    usageLimit: promotion?.usageLimit ? String(promotion.usageLimit) : "",
  };
};

const toRequest = (values: PromotionValues): PromotionRequest => ({
  name: values.name.trim(),
  code: values.code,
  type: values.type,
  value: Number(values.value),
  maxDiscount: values.type === "PERCENT" && values.maxDiscount ? Number(values.maxDiscount) : null,
  minNights: Number(values.minNights),
  minOrderAmount: values.minOrderAmount ? Number(values.minOrderAmount) : null,
  roomTypeIds: values.allRoomTypes ? [] : values.roomTypeIds,
  startDate: values.startDate,
  endDate: values.endDate,
  weekdays: values.weekdays,
  usageLimit: values.usageLimit ? Number(values.usageLimit) : null,
});

/** Mã voucher: viết hoa, bỏ dấu, chỉ giữ chữ và số */
const toCode = (value: string) =>
  value.normalize("NFD").replace(/\p{M}/gu, "").replace(/đ/gi, "D").toUpperCase().replace(/[^A-Z0-9]/g, "").slice(0, 20);

const FieldError = ({ message }: { message?: string | string[] }) =>
  message ? <p className="mt-1 text-xs font-semibold text-red-500">{Array.isArray(message) ? message[0] : message}</p> : null;

/** Phần nội dung form (cần useFormikContext cho các ô tùy biến) */
const FormBody = ({ roomTypes, codeLocked }: { roomTypes: RoomTypeDto[]; codeLocked: boolean }) => {
  const { values, errors, touched, setFieldValue, setFieldTouched } = useFormikContext<PromotionValues>();
  const show = (key: keyof PromotionValues) => (touched[key] ? (errors[key] as string | undefined) : undefined);
  const preview = values.value && /^\d+$/.test(values.value) ? toRequest(values) : null;

  return (
    <>
      <TextField idPrefix="promotion" name="name" label="Tên chương trình" icon={LocalOfferOutlined} required placeholder="VD: Ưu đãi lễ hội cuối năm" hint="Tối đa 60 ký tự, hiển thị cho khách." />
      <div className="grid grid-cols-1 gap-5 sm:grid-cols-2">
        <div>
          <label htmlFor="promotion-code" className="block text-sm font-semibold text-slate-700">Mã voucher <span className="text-red-500">*</span></label>
          <input
            id="promotion-code"
            value={values.code}
            disabled={codeLocked}
            onChange={(event) => { void setFieldValue("code", toCode(event.target.value)); }}
            onBlur={() => { void setFieldTouched("code", true); }}
            placeholder="VD: FESTIVE25"
            className={`${inputClassName(!!show("code"), false)} mt-1.5 font-mono uppercase tracking-wider disabled:opacity-60`}
          />
          {show("code") ? <FieldError message={show("code")} /> : <p className="mt-1 text-xs text-slate-500">{codeLocked ? "Mã đã có khách dùng nên không đổi được." : "Tự viết hoa, bỏ dấu và khoảng trắng."}</p>}
        </div>
        <div>
          <p className="text-sm font-semibold text-slate-700">Mức giảm <span className="text-red-500">*</span></p>
          <div className="mt-1.5 grid grid-cols-[1fr_1fr] gap-2">
            <select aria-label="Loại giảm giá" value={values.type} onChange={(event) => { void setFieldValue("type", event.target.value); void setFieldValue("value", ""); }} className={inputClassName(false, false)}>
              <option value="PERCENT">Theo phần trăm</option>
              <option value="FIXED_AMOUNT">Số tiền cố định</option>
            </select>
            <div className="relative">
              <input
                aria-label="Giá trị giảm"
                inputMode="numeric"
                value={values.value}
                onChange={(event) => { void setFieldValue("value", event.target.value.replace(/\D/g, "")); }}
                onBlur={() => { void setFieldTouched("value", true); }}
                placeholder={values.type === "PERCENT" ? "15" : "300000"}
                className={`${inputClassName(!!show("value"), false)} pr-9`}
              />
              <span className="pointer-events-none absolute right-3 top-1/2 -translate-y-1/2 text-sm font-semibold text-slate-400">{values.type === "PERCENT" ? "%" : "₫"}</span>
            </div>
          </div>
          <FieldError message={show("value") && (values.type === "PERCENT" ? "Phần trăm từ 1 đến 90" : "Từ 10.000 ₫ đến 50.000.000 ₫")} />
        </div>
      </div>

      <div className="grid grid-cols-1 gap-5 sm:grid-cols-3">
        {values.type === "PERCENT" && <TextField idPrefix="promotion" name="maxDiscount" label="Giảm tối đa (VND)" inputMode="numeric" placeholder="Không giới hạn" />}
        <TextField idPrefix="promotion" name="minNights" label="Số đêm tối thiểu" required inputMode="numeric" />
        <TextField idPrefix="promotion" name="minOrderAmount" label="Đơn tối thiểu (VND)" inputMode="numeric" placeholder="Không yêu cầu" />
      </div>

      <div>
        <label className="mb-2 flex items-center gap-2 text-sm font-semibold text-slate-700">
          <input type="checkbox" checked={values.allRoomTypes} onChange={(event) => { void setFieldValue("allRoomTypes", event.target.checked); }} className="h-4 w-4 accent-[#1677FF]" />
          Áp dụng cho mọi hạng phòng
        </label>
        {!values.allRoomTypes && (
          <RoomTypeChecklist roomTypes={roomTypes} value={values.roomTypeIds} onChange={(ids) => { void setFieldValue("roomTypeIds", ids); void setFieldTouched("roomTypeIds", true, false); }} error={show("roomTypeIds")} />
        )}
      </div>

      <div className="grid grid-cols-1 gap-5 sm:grid-cols-2">
        <div>
          <p className="text-sm font-semibold text-slate-700">Thời gian lưu trú được áp dụng <span className="text-red-500">*</span></p>
          <div className="mt-1.5 grid grid-cols-2 gap-2">
            <input type="date" aria-label="Từ ngày" value={values.startDate} onChange={(event) => { void setFieldValue("startDate", event.target.value); }} className={inputClassName(!!show("startDate"), false)} />
            <input type="date" aria-label="Đến ngày" value={values.endDate} min={values.startDate} onChange={(event) => { void setFieldValue("endDate", event.target.value); void setFieldTouched("endDate", true, false); }} className={inputClassName(!!show("endDate"), false)} />
          </div>
          <FieldError message={show("startDate") ?? show("endDate")} />
        </div>
        <TextField idPrefix="promotion" name="usageLimit" label="Giới hạn lượt dùng" inputMode="numeric" placeholder="Không giới hạn" />
      </div>

      <WeekdayPicker value={values.weekdays} onChange={(days) => { void setFieldValue("weekdays", days); void setFieldTouched("weekdays", true, false); }} error={show("weekdays")} />

      {preview && (
        <p className="rounded-2xl bg-blue-50/70 p-3 text-sm text-slate-700 dark:bg-blue-500/10" aria-live="polite">
          Khách nhập <strong className="font-mono">{preview.code || "…"}</strong> được giảm <strong>{discountLabel(preview)}</strong> cho {roomTypesLabel(preview.roomTypeIds, roomTypes).toLowerCase()}; {conditionsLabel(preview).toLowerCase()}.
        </p>
      )}
    </>
  );
};

interface PromotionFormModalProps {
  open: boolean;
  promotion: PromotionDto | null;
  roomTypes: RoomTypeDto[];
  onClose: () => void;
  /** Ném PromotionFieldError để báo lỗi tại ô tương ứng */
  onSubmit: (request: PromotionRequest) => Promise<void>;
}

const FORM_ID = "promotion-form";

export const PromotionFormModal = ({ open, promotion, roomTypes, onClose, onSubmit }: PromotionFormModalProps) => {
  const handleSubmit = async (values: PromotionValues, helpers: FormikHelpers<PromotionValues>) => {
    try {
      await onSubmit(toRequest(values));
    } catch (error) {
      if (error instanceof PromotionFieldError) {
        void helpers.setFieldTouched(error.field, true, false);
        helpers.setFieldError(error.field, error.message);
        toast.error(error.message);
      } else {
        toast.error(error instanceof Error ? error.message : "Không lưu được khuyến mãi.");
      }
    }
  };

  return (
    <Formik<PromotionValues> key={promotion?.id ?? "new"} initialValues={toValues(promotion)} validationSchema={schema} enableReinitialize onSubmit={handleSubmit}>
      {({ isSubmitting }) => (
        <Overlay
          open={open}
          onClose={onClose}
          widthClass="max-w-2xl"
          title={promotion ? "Sửa chương trình khuyến mãi" : "Tạo chương trình khuyến mãi"}
          subtitle="Mã áp dụng khi khách đặt phòng trên MeGo; giảm giá do khách sạn tài trợ."
          footer={
            <div className="flex justify-end gap-2">
              <button type="button" onClick={onClose} className="rounded-xl px-4 py-2.5 text-sm font-semibold text-slate-600 hover:bg-slate-100">Hủy</button>
              <button type="submit" form={FORM_ID} disabled={isSubmitting} className="inline-flex items-center gap-2 rounded-xl bg-[#004CCD] px-5 py-2.5 text-sm font-semibold text-white hover:bg-[#003db3] disabled:opacity-60">
                {isSubmitting && <span className="h-4 w-4 animate-spin rounded-full border-2 border-white border-t-transparent" />}
                {promotion ? "Lưu thay đổi" : "Tạo & kích hoạt"}
              </button>
            </div>
          }
        >
          <Form id={FORM_ID} noValidate className="space-y-5">
            <FormBody roomTypes={roomTypes} codeLocked={!!promotion && promotion.usedCount > 0} />
          </Form>
        </Overlay>
      )}
    </Formik>
  );
};

export default PromotionFormModal;
