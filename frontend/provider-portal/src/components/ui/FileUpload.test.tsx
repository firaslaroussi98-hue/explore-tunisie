import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import React, { useState } from 'react';

// Reusable FileUpload component test
interface FileUploadProps {
  onUpload: (file: File) => Promise<void> | void;
  allowedTypes?: string[];
  maxSizeMB?: number;
}

const FileUpload: React.FC<FileUploadProps> = ({
  onUpload,
  allowedTypes = ['image/jpeg', 'image/png', 'application/pdf'],
  maxSizeMB = 5,
}) => {
  const [error, setError] = useState<string | null>(null);
  const [uploading, setUploading] = useState(false);

  const handleChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;

    if (!allowedTypes.includes(file.type)) {
      setError(`File type ${file.type} not allowed`);
      return;
    }

    if (file.size > maxSizeMB * 1024 * 1024) {
      setError(`File size exceeds ${maxSizeMB}MB limit`);
      return;
    }

    setError(null);
    setUploading(true);
    try {
      await onUpload(file);
    } catch {
      setError('Upload failed');
    } finally {
      setUploading(false);
    }
  };

  return (
    <div>
      <label htmlFor="file-input" className="block text-sm font-medium">
        Upload Document
      </label>
      <input
        id="file-input"
        type="file"
        onChange={handleChange}
        disabled={uploading}
        aria-label="Upload Document"
      />
      {uploading && <span>Uploading...</span>}
      {error && <div role="alert" className="text-red-600">{error}</div>}
    </div>
  );
};

describe('FileUpload Component', () => {
  it('triggers onUpload callback when valid file is selected', async () => {
    const handleUpload = vi.fn().mockResolvedValue(undefined);
    render(<FileUpload onUpload={handleUpload} />);

    const file = new File(['dummy content'], 'license.pdf', { type: 'application/pdf' });
    const input = screen.getByLabelText(/upload document/i);

    fireEvent.change(input, { target: { files: [file] } });

    await waitFor(() => {
      expect(handleUpload).toHaveBeenCalledWith(file);
    });
  });

  it('rejects disallowed file types', async () => {
    const handleUpload = vi.fn();
    render(<FileUpload onUpload={handleUpload} allowedTypes={['image/png']} />);

    const file = new File(['virus'], 'bad.exe', { type: 'application/x-msdownload' });
    const input = screen.getByLabelText(/upload document/i);

    fireEvent.change(input, { target: { files: [file] } });

    expect(screen.getByRole('alert')).toHaveTextContent(/not allowed/i);
    expect(handleUpload).not.toHaveBeenCalled();
  });

  it('rejects files larger than maxSizeMB', async () => {
    const handleUpload = vi.fn();
    render(<FileUpload onUpload={handleUpload} maxSizeMB={1} />);

    // Create a 2MB dummy file
    const largeContent = new Uint8Array(2 * 1024 * 1024);
    const file = new File([largeContent], 'large.pdf', { type: 'application/pdf' });
    const input = screen.getByLabelText(/upload document/i);

    fireEvent.change(input, { target: { files: [file] } });

    expect(screen.getByRole('alert')).toHaveTextContent(/exceeds 1MB limit/i);
    expect(handleUpload).not.toHaveBeenCalled();
  });
});
