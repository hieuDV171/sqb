import axios from 'axios';
import { axiosClient } from '@/api/axiosClient';
import type { GlobalResponse } from '@/types/response.types';
import type {
  MediaPurpose,
  MediaUploadResponse,
  PresignMediaRequest,
  PresignMediaResponse,
  MediaVerifyResponse,
} from '@/types/media.types';

interface PreparedUpload {
  file: File;
  dimensions?: { width: number; height: number };
}

/**
 * Tự động nén ảnh sang định dạng WebP bằng HTML5 Canvas để tối ưu 90-95% dung lượng lưu trữ R2:
 * - Avatar: Tối đa 512px, chất lượng 85%
 * - Cover: Tối đa 1280px, chất lượng 82%
 * - Khác (Post, Question, Chat): Tối đa 1920px, chất lượng 82%
 * - Bỏ qua tệp GIF (giữ animation) và SVG (vector)
 */
async function compressImageIfNeeded(file: File, purpose: MediaPurpose = 'QUESTION'): Promise<PreparedUpload> {
  // Chỉ nén các tệp hình ảnh, bỏ qua GIF và SVG
  if (!file.type.startsWith('image/') || file.type === 'image/gif' || file.type === 'image/svg+xml') {
    return { file };
  }

  // Cấu hình kích thước trần theo mục đích
  let maxDimension = 1920;
  let quality = 0.82;
  if (purpose === 'AVATAR' || purpose === 'BADGE_ICON') {
    maxDimension = 512;
    quality = 0.85;
  } else if (purpose === 'COVER') {
    maxDimension = 1280;
    quality = 0.82;
  }

  return new Promise<PreparedUpload>((resolve) => {
    const img = new Image();
    const objectUrl = URL.createObjectURL(file);

    img.onload = () => {
      URL.revokeObjectURL(objectUrl);
      let { width, height } = img;
      const original = { file, dimensions: { width, height } };

      // Tính toán tỉ lệ scale giữ nguyên aspect ratio
      if (width > maxDimension || height > maxDimension) {
        if (width > height) {
          height = Math.round((height * maxDimension) / width);
          width = maxDimension;
        } else {
          width = Math.round((width * maxDimension) / height);
          height = maxDimension;
        }
      }

      const canvas = document.createElement('canvas');
      canvas.width = width;
      canvas.height = height;

      const ctx = canvas.getContext('2d');
      if (!ctx) {
        resolve(original); // Fallback nếu không lấy được 2d context
        return;
      }

      ctx.drawImage(img, 0, 0, width, height);

      canvas.toBlob(
        (blob) => {
          if (!blob || blob.size >= file.size) {
            // Nếu nén không làm giảm dung lượng (rất hiếm), giữ nguyên file gốc
            resolve(original);
            return;
          }

          // Thay đuôi mở rộng thành .webp
          const newName = file.name.replace(/\.[^/.]+$/, '') + '.webp';
          const compressedFile = new File([blob], newName, {
            type: 'image/webp',
            lastModified: Date.now(),
          });

          resolve({ file: compressedFile, dimensions: { width, height } });
        },
        'image/webp',
        quality
      );
    };

    img.onerror = () => {
      URL.revokeObjectURL(objectUrl);
      resolve({ file }); // Fallback an toàn nếu có lỗi giải mã ảnh
    };

    img.src = objectUrl;
  });
}

function throwPresignedUploadError(error: unknown): never {
  const message = typeof error === 'object' && error !== null &&
    'message' in error && typeof error.message === 'string' ? error.message : undefined;
  throw new Error(message || 'Tải tệp media lên S3/R2 thất bại', { cause: error });
}

export const mediaService = {
  /**
   * Upload file media qua Presigned URL. Mặc định nén ảnh, trừ khi cần giữ bản gốc.
   * Bước 1: Gọi BE POST /medias/presign lấy uploadUrl (Presigned PUT) và publicUrl
   * Bước 2: Upload trực tiếp payload file từ Browser lên Cloudflare R2 qua HTTP PUT
   */
  uploadViaPresign: async (
    file: File,
    purpose: MediaPurpose = 'QUESTION',
    options?: { preserveOriginal?: boolean },
  ): Promise<{ objectKey: string; publicUrl: string; expiresInSeconds: number; dimensions?: PreparedUpload['dimensions'] }> => {
    const { file: processedFile, dimensions } = options?.preserveOriginal
      ? { file }
      : await compressImageIfNeeded(file, purpose).catch(throwPresignedUploadError);
    const contentType = processedFile.type || 'application/octet-stream';
    const presignPayload: PresignMediaRequest = {
      files: [{
        fileName: processedFile.name,
        fileSize: processedFile.size,
        contentType,
        purpose,
      }],
    };

    const presignRes = await axiosClient.post<GlobalResponse<PresignMediaResponse>, GlobalResponse<PresignMediaResponse>>(
      '/medias/presign',
      presignPayload,
    ).catch(throwPresignedUploadError);
    const presignedItem = presignRes?.data?.presignedUrls?.[0];
    if (!presignedItem?.uploadUrl) {
      throw new Error('Không nhận được Presigned Upload URL từ máy chủ');
    }

    // PUT trực tiếp lên R2 bằng axios thường để không gửi Bearer token của App.
    await axios.put(presignedItem.uploadUrl, processedFile, {
      headers: { 'Content-Type': contentType },
    }).catch(throwPresignedUploadError);

    return {
      objectKey: presignedItem.objectKey,
      publicUrl: presignedItem.publicUrl,
      expiresInSeconds: presignedItem.expiresInSeconds,
      dimensions,
    };
  },

  /**
   * Upload trực tiếp dạng multipart qua Backend.
   */
  uploadMedia: async (
    file: File,
    purpose: MediaPurpose = 'QUESTION'
  ): Promise<MediaUploadResponse> => {
    const { file: processedFile } = await compressImageIfNeeded(file, purpose);

    const formData = new FormData();
    formData.append('file', processedFile);

    const response = await axiosClient.post<unknown, GlobalResponse<MediaUploadResponse>>(
      `/medias/upload?purpose=${purpose}`,
      formData,
      {
        headers: {
          'Content-Type': 'multipart/form-data',
        },
      }
    );

    if (response.data?.url) {
      return response.data;
    }
    throw new Error('Không nhận được thông tin tệp tải lên từ máy chủ');
  },

  /**
   * Tối ưu hóa: Kiểm tra Batch toàn bộ danh sách URL ảnh xem có ảnh nào bị thiếu trên R2 không.
   * Gửi đúng 1 request duy nhất POST /medias/verify lên server thay vì tải N ảnh qua mạng từ Client.
   */
  verifyMedias: async (urls: string[]): Promise<string[]> => {
    const validUrls = urls.filter((u) => u && !u.startsWith('blob:') && !u.startsWith('data:'));
    if (validUrls.length === 0) return [];

    const response = await axiosClient.post<unknown, GlobalResponse<MediaVerifyResponse>>('/medias/verify', {
      urls: validUrls,
    });
    return response.data.missingUrls;
  },
};
