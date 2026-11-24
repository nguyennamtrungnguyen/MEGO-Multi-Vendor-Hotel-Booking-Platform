import { useEffect, useState } from "react";
import { Form, Formik, useField, type FormikHelpers } from "formik";
import * as Yup from "yup";
import { toast } from "react-toastify";
import AccountBalanceOutlined from "@mui/icons-material/AccountBalanceOutlined";
import CreditCardOutlined from "@mui/icons-material/CreditCardOutlined";
import InfoOutlined from "@mui/icons-material/InfoOutlined";
import PersonOutlineOutlined from "@mui/icons-material/PersonOutlineOutlined";
import { VN_BANKS } from "../../data/onboardingMock";
import partnerFinanceApi, { maskAccount } from "../../services/partnerFinanceApi";
import type { PayoutAccountDto } from "../../types/backend.types";
import { FieldShell, TextField } from "../onboarding/FormField";
import { inputClassName } from "../onboarding/formStyles";
import LoadError from "../shared/LoadError";
import SaveBar from "../shared/SaveBar";
import DirtyReporter from "./DirtyReporter";

interface AccountValues {
  bankName: string;
  bankAccountNumber: string;
  bankAccountHolder: string;
}

const shortName = (fullName: string) => fullName.split(" – ")[0];

/** Hồ sơ cũ có thể lưu mã ngân hàng ("VCB") hoặc tên ngắn ("Vietcombank"): quy về tên ngắn trong danh sách. */
const canonicalBank = (stored: string | null): string => {
  if (!stored) return "";
  const text = stored.trim();
  const byCode = VN_BANKS.find((bank) => bank.code.toLowerCase() === text.toLowerCase());
  if (byCode) return shortName(byCode.name);
  const byName = VN_BANKS.find((bank) => shortName(bank.name).toLowerCase() === text.toLowerCase());
  return byName ? shortName(byName.name) : text;
};

const toValues = (account: PayoutAccountDto): AccountValues => ({
  bankName: canonicalBank(account.bankName),
  bankAccountNumber: account.bankAccountNumber ?? "",
  bankAccountHolder: account.bankAccountHolder ?? "",
});

const schema = Yup.object({
  bankName: Yup.string().required("Vui lòng chọn ngân hàng"),
  bankAccountNumber: Yup.string()
    .required("Vui lòng nhập số tài khoản")
    .test("digits", "Số tài khoản chỉ gồm chữ số, dài 6–20 ký tự", (value) => /^\d{6,20}$/.test((value ?? "").replace(/[\s.-]/g, ""))),
  bankAccountHolder: Yup.string().trim().min(2, "Vui lòng nhập tên chủ tài khoản").max(150, "Tối đa 150 ký tự").required("Vui lòng nhập tên chủ tài khoản"),
});

const BankSelect = () => {
  const [field, meta] = useField<string>("bankName");
  const error = meta.touched ? meta.error : undefined;
  const known = VN_BANKS.some((bank) => shortName(bank.name) === field.value);
  return (
    <FieldShell id="payout-bankName" label="Ngân hàng nhận tiền" required error={error}>
      <div className="relative">
        <AccountBalanceOutlined sx={{ fontSize: 18 }} className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
        <select {...field} id="payout-bankName" aria-invalid={!!error} className={inputClassName(!!error)}>
          <option value="">Chọn ngân hàng</option>
          {field.value && !known && <option value={field.value}>{field.value}</option>}
          {VN_BANKS.map((bank) => <option key={bank.code} value={shortName(bank.name)}>{bank.name}</option>)}
        </select>
      </div>
    </FieldShell>
  );
};

interface PayoutAccountTabProps {
  onDirtyChange: (dirty: boolean) => void;
}

interface LoadState {
  requestId: number;
  account: PayoutAccountDto | null;
  error: string | null;
}

/** Tab "Tài khoản nhận tiền": chủ cơ sở xem và sửa tài khoản ngân hàng MeGo chuyển doanh thu vào. */
export const PayoutAccountTab = ({ onDirtyChange }: PayoutAccountTabProps) => {
  const [requestId, setRequestId] = useState(1);
  const [state, setState] = useState<LoadState>({ requestId: 0, account: null, error: null });

  useEffect(() => {
    let cancelled = false;
    partnerFinanceApi
      .getPayoutAccount()
      .then((account) => { if (!cancelled) setState({ requestId, account, error: null }); })
      .catch((error: unknown) => { if (!cancelled) setState({ requestId, account: null, error: error instanceof Error ? error.message : "Không tải được tài khoản nhận tiền." }); });
    return () => { cancelled = true; };
  }, [requestId]);

  if (state.error) return <LoadError message={state.error} onRetry={() => setRequestId((id) => id + 1)} />;
  if (!state.account) return <div className="h-64 animate-pulse rounded-2xl bg-slate-100" aria-busy="true" aria-label="Đang tải tài khoản nhận tiền" />;

  const account = state.account;
  const hasAccount = !!account.bankAccountNumber;

  const handleSubmit = async (values: AccountValues, helpers: FormikHelpers<AccountValues>) => {
    const last4 = values.bankAccountNumber.replace(/\D/g, "").slice(-4);
    if (!window.confirm(`Đổi tài khoản nhận tiền sang ${values.bankName} ····${last4}?\nTừ lần chuyển tiếp theo, MeGo sẽ chuyển doanh thu vào tài khoản này.`)) return;
    try {
      const saved = await partnerFinanceApi.updatePayoutAccount({
        bankName: values.bankName,
        bankAccountNumber: values.bankAccountNumber,
        bankAccountHolder: values.bankAccountHolder,
      });
      setState((current) => ({ ...current, account: saved }));
      helpers.resetForm({ values: toValues(saved) });
      toast.success("Đã lưu tài khoản nhận tiền.");
    } catch (error) {
      toast.error(error instanceof Error ? error.message : "Không lưu được tài khoản nhận tiền.");
    }
  };

  return (
    <Formik<AccountValues> initialValues={toValues(account)} validationSchema={schema} onSubmit={handleSubmit} enableReinitialize={false}>
      {({ dirty, isSubmitting, resetForm }) => (
        <Form noValidate className="space-y-6">
          <DirtyReporter onChange={onDirtyChange} />

          <div className={`flex gap-3 rounded-2xl p-4 text-sm leading-relaxed ${hasAccount ? "bg-blue-50 text-blue-900" : "bg-amber-50 text-amber-900"}`}>
            <InfoOutlined sx={{ fontSize: 20 }} className="mt-0.5 shrink-0" />
            <div className="space-y-1">
              {hasAccount ? (
                <p>
                  Hiện MeGo chuyển doanh thu vào tài khoản <strong>{account.bankName} {maskAccount(account.bankAccountNumber)}</strong> ngay sau khi khách trả phòng.
                </p>
              ) : (
                <p><strong>Chưa có tài khoản nhận tiền.</strong> Doanh thu vẫn được ghi nhận nhưng nằm trong ví cho đến khi bạn khai báo tài khoản ở dưới.</p>
              )}
              <p className="text-xs opacity-80">Lệnh chuyển tiền đã tạo trước đó giữ nguyên tài khoản cũ. Chỉ chủ cơ sở mới xem và sửa được mục này.</p>
            </div>
          </div>

          <div className="grid grid-cols-1 gap-5 sm:grid-cols-2">
            <BankSelect />
            <TextField idPrefix="payout" name="bankAccountNumber" label="Số tài khoản" icon={CreditCardOutlined} required inputMode="numeric" placeholder="Chỉ nhập chữ số" />
            <div className="sm:col-span-2">
              <TextField
                idPrefix="payout"
                name="bankAccountHolder"
                label="Tên chủ tài khoản"
                icon={PersonOutlineOutlined}
                required
                placeholder="VD: CONG TY TNHH DU LICH BIEN XANH"
                hint="Nhập đúng tên đăng ký tại ngân hàng (hệ thống tự viết hoa) để chuyển tiền không bị trả lại."
              />
            </div>
          </div>

          <SaveBar dirty={dirty} saving={isSubmitting} onReset={() => resetForm()} />
        </Form>
      )}
    </Formik>
  );
};

export default PayoutAccountTab;
