import apiClient, { rethrowClientError } from "../../../services/apiClient";

export const IMAGE_MAX_BYTES = 5 * 1024 * 1024;

/** Lỗi hiển thị cho đối tác nếu file không phải ảnh hoặc quá 5 MB; null nếu hợp lệ. */
export const imageFileError = (file: File): string | null => {
  if (!file.type.startsWith("image/")) return "Chỉ chọn file ảnh (JPG, PNG, WEBP...).";
  if (file.size > IMAGE_MAX_BYTES) return "Ảnh tối đa 5 MB.";
  return null;
};

/** Tải một ảnh từ máy lên máy chủ (POST /api/upload), trả về đường dẫn ảnh (/uploads/...). */
export const uploadImage = async (file: File): Promise<string> => {
  const problem = imageFileError(file);
  if (problem) throw new Error(problem);
  const formData = new FormData();
  formData.append("file", file);
  try {
    const res = await apiClient.post<{ url: string }>("/upload", formData, { headers: { "Content-Type": "multipart/form-data" } });
    if (!res.data?.url) throw new Error("Không nhận được đường dẫn ảnh từ máy chủ.");
    return res.data.url;
  } catch (error) {
    rethrowClientError(error);
    throw new Error("Không thể tải ảnh lên máy chủ. Vui lòng thử lại.", { cause: error });
  }
};
