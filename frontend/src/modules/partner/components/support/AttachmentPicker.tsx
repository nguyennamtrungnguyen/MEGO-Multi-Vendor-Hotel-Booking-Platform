import { useRef } from "react";
import AttachFileOutlined from "@mui/icons-material/AttachFileOutlined";
import CloseOutlined from "@mui/icons-material/CloseOutlined";
import { ALLOWED_EXTENSIONS, MAX_ATTACHMENTS } from "../../services/partnerSupportApi";
import { fileSize } from "./supportMeta";

/** Chọn tệp đính kèm (ảnh chụp màn hình, log, PDF); kiểm tra kích thước/định dạng do form gọi attachmentError. */
export const AttachmentPicker = ({ files, onChange, compact = false }: { files: File[]; onChange: (files: File[]) => void; compact?: boolean }) => {
  const inputRef = useRef<HTMLInputElement>(null);
  const accept = ALLOWED_EXTENSIONS.map((ext) => `.${ext}`).join(",");

  return (
    <div>
      <input
        ref={inputRef}
        type="file"
        multiple
        accept={accept}
        className="sr-only"
        aria-label="Chọn tệp đính kèm"
        onChange={(event) => {
          onChange([...files, ...Array.from(event.target.files ?? [])]);
          event.target.value = "";
        }}
      />
      {compact ? (
        <button type="button" onClick={() => inputRef.current?.click()} className="inline-flex items-center gap-1 rounded-lg px-2 py-1.5 text-xs font-semibold text-slate-600 hover:bg-slate-100" disabled={files.length >= MAX_ATTACHMENTS}>
          <AttachFileOutlined sx={{ fontSize: 16 }} /> Đính kèm
        </button>
      ) : (
        <button
          type="button"
          onClick={() => inputRef.current?.click()}
          disabled={files.length >= MAX_ATTACHMENTS}
          className="flex w-full flex-col items-center gap-1 rounded-2xl border-2 border-dashed border-slate-300 px-4 py-5 text-center text-sm text-slate-600 hover:border-[#1677FF] disabled:opacity-50"
        >
          <AttachFileOutlined className="text-[#1677FF]" />
          <span className="font-semibold">Chọn ảnh chụp màn hình hoặc tệp log</span>
          <span className="text-xs text-slate-500">{ALLOWED_EXTENSIONS.join(", ")} · tối đa {MAX_ATTACHMENTS} tệp, mỗi tệp ≤ 25 MB</span>
        </button>
      )}
      {files.length > 0 && (
        <ul className="mt-2 space-y-1">
          {files.map((file, index) => (
            <li key={`${file.name}-${index}`} className="flex items-center gap-2 rounded-xl bg-slate-50 px-3 py-1.5 text-xs dark:bg-white/5">
              <span className="min-w-0 flex-1 truncate font-semibold text-slate-800">{file.name}</span>
              <span className="text-slate-500">{fileSize(file.size)}</span>
              <button type="button" onClick={() => onChange(files.filter((_, i) => i !== index))} className="rounded p-0.5 text-slate-400 hover:text-red-500" aria-label={`Bỏ ${file.name}`}>
                <CloseOutlined sx={{ fontSize: 15 }} />
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
};

export default AttachmentPicker;
