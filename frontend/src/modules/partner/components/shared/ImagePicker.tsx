import { useRef, useState, type ChangeEvent } from "react";
import { toast } from "react-toastify";
import AddPhotoAlternateOutlined from "@mui/icons-material/AddPhotoAlternateOutlined";
import CloseRounded from "@mui/icons-material/CloseRounded";
import { uploadImage } from "../../services/partnerUploadApi";

interface ImagePickerProps {
  /** Đường dẫn các ảnh đã có / vừa tải */
  urls: string[];
  onChange: (urls: string[]) => void;
  max: number;
  label: string;
  hint?: string;
  error?: string;
}

/** Chọn ảnh từ máy (nhiều ảnh một lần), tải lên rồi hiển thị ảnh xem trước; không nhập đường dẫn thủ công. */
export const ImagePicker = ({ urls, onChange, max, label, hint, error }: ImagePickerProps) => {
  const inputRef = useRef<HTMLInputElement>(null);
  const [uploading, setUploading] = useState(false);

  const handleFiles = async (event: ChangeEvent<HTMLInputElement>) => {
    const files = Array.from(event.target.files ?? []);
    event.target.value = "";
    if (files.length === 0) return;
    const room = max - urls.length;
    if (room <= 0) {
      toast.error(`Tối đa ${max} ảnh.`);
      return;
    }
    if (files.length > room) toast.warning(`Chỉ thêm được ${room} ảnh nữa, các ảnh dư đã bị bỏ qua.`);
    setUploading(true);
    const added: string[] = [];
    for (const file of files.slice(0, room)) {
      try {
        added.push(await uploadImage(file));
      } catch (err) {
        toast.error(`${file.name}: ${err instanceof Error ? err.message : "Không tải được ảnh."}`);
      }
    }
    if (added.length > 0) onChange([...urls, ...added]);
    setUploading(false);
  };

  return (
    <div>
      <div className="mb-1.5 flex items-center justify-between gap-2">
        <span className="text-sm font-semibold text-slate-700">{label}</span>
        <span className="text-xs text-slate-500">{urls.length}/{max} ảnh</span>
      </div>
      {urls.length > 0 && (
        <ul className="mb-3 grid grid-cols-3 gap-2 sm:grid-cols-4">
          {urls.map((url, index) => (
            <li key={url} className="relative aspect-[4/3] overflow-hidden rounded-xl border border-slate-200 bg-slate-100">
              <img src={url} alt={`Ảnh ${index + 1}`} className="h-full w-full object-cover" />
              <button
                type="button"
                onClick={() => onChange(urls.filter((_, i) => i !== index))}
                aria-label={`Xóa ảnh ${index + 1}`}
                className="absolute right-1 top-1 flex h-6 w-6 items-center justify-center rounded-full bg-black/60 text-white hover:bg-red-500"
              >
                <CloseRounded sx={{ fontSize: 15 }} />
              </button>
            </li>
          ))}
        </ul>
      )}
      <input ref={inputRef} type="file" accept="image/*" multiple className="hidden" onChange={(event) => { void handleFiles(event); }} />
      <button
        type="button"
        disabled={uploading || urls.length >= max}
        onClick={() => inputRef.current?.click()}
        className="inline-flex items-center gap-1.5 rounded-xl bg-emerald-50 px-4 py-2.5 text-sm font-semibold text-emerald-600 hover:bg-emerald-100 disabled:opacity-50"
      >
        <AddPhotoAlternateOutlined sx={{ fontSize: 18 }} /> {uploading ? "Đang tải ảnh..." : "Chọn ảnh từ máy"}
      </button>
      {error ? <p className="mt-1.5 text-xs font-semibold text-red-500">{error}</p> : hint && <p className="mt-1.5 text-xs text-slate-500">{hint}</p>}
    </div>
  );
};
