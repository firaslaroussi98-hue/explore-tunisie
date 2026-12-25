import React from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { providerApi } from '@/lib/api';
import { Card, CardHeader, CardTitle } from '@/components/ui/Card';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { Textarea } from '@/components/ui/Textarea';
import { Badge } from '@/components/ui/Badge';
import {
  providerProfileSchema,
  type ProviderProfileFormData,
} from '@/lib/validation/schemas';
import { CheckCircle, AlertCircle, Upload } from 'lucide-react';

export const ProfilePage: React.FC = () => {
  const queryClient = useQueryClient();

  const { data: profile, isLoading } = useQuery({
    queryKey: ['provider-profile'],
    queryFn: providerApi.getProfile,
  });

  const updateProfileMutation = useMutation({
    mutationFn: providerApi.updateProfile,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['provider-profile'] });
    },
  });

  const uploadDocumentMutation = useMutation({
    mutationFn: providerApi.uploadDocument,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['provider-profile'] });
    },
  });

  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<ProviderProfileFormData>({
    resolver: zodResolver(providerProfileSchema),
    defaultValues: profile,
  });

  const onSubmit = (data: ProviderProfileFormData) => {
    updateProfileMutation.mutate(data);
  };

  const handleDocumentUpload = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (file) {
      uploadDocumentMutation.mutate(file);
    }
  };

  const getVerificationStatusBadge = () => {
    switch (profile?.verificationStatus) {
      case 'VERIFIED':
        return (
          <Badge variant="success">
            <CheckCircle className="w-4 h-4 mr-1" />
            Verified
          </Badge>
        );
      case 'PENDING':
        return (
          <Badge variant="warning">
            <AlertCircle className="w-4 h-4 mr-1" />
            Pending Verification
          </Badge>
        );
      case 'REJECTED':
        return (
          <Badge variant="error">
            <AlertCircle className="w-4 h-4 mr-1" />
            Verification Rejected
          </Badge>
        );
      default:
        return null;
    }
  };

  if (isLoading) {
    return (
      <div className="flex items-center justify-center h-64">
        <div className="animate-spin rounded-full h-12 w-12 border-b-2 border-blue-600" />
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <h1 className="text-3xl font-bold text-gray-900">Provider Profile</h1>
        {getVerificationStatusBadge()}
      </div>

      <Card>
        <CardHeader>
          <CardTitle>Business Information</CardTitle>
        </CardHeader>
        <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
          <Input
            label="Business Name"
            {...register('businessName')}
            error={errors.businessName?.message}
            required
          />
          <Input
            label="Business Type"
            {...register('businessType')}
            error={errors.businessType?.message}
            required
          />
          <div className="grid grid-cols-2 gap-4">
            <Input
              label="Contact Email"
              type="email"
              {...register('contactEmail')}
              error={errors.contactEmail?.message}
              required
            />
            <Input
              label="Contact Phone"
              {...register('contactPhone')}
              error={errors.contactPhone?.message}
              required
            />
          </div>
          <Input
            label="Address"
            {...register('address')}
            error={errors.address?.message}
            required
          />
          <div className="grid grid-cols-2 gap-4">
            <Input
              label="City"
              {...register('city')}
              error={errors.city?.message}
              required
            />
            <Input
              label="Country"
              {...register('country')}
              error={errors.country?.message}
              required
            />
          </div>
          <Textarea
            label="Description"
            {...register('description')}
            error={errors.description?.message}
            rows={6}
            required
          />
          <div className="flex justify-end">
            <Button
              type="submit"
              loading={updateProfileMutation.isPending}
              disabled={updateProfileMutation.isPending}
            >
              Save Changes
            </Button>
          </div>
        </form>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Verification Documents</CardTitle>
        </CardHeader>
        <div className="space-y-4">
          <p className="text-sm text-gray-600">
            Upload official documents to verify your business. Accepted formats: PDF,
            JPG, PNG
          </p>

          {profile?.documents && profile.documents.length > 0 && (
            <div className="space-y-2">
              <h4 className="font-medium text-gray-900">Uploaded Documents</h4>
              <ul className="space-y-2">
                {profile.documents.map((doc) => (
                  <li
                    key={doc.id}
                    className="flex items-center justify-between p-3 bg-gray-50 rounded-lg"
                  >
                    <div>
                      <p className="font-medium text-gray-900">{doc.type}</p>
                      <p className="text-sm text-gray-500">
                        Uploaded on {new Date(doc.uploadedAt).toLocaleDateString()}
                      </p>
                    </div>
                    <a
                      href={doc.url}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="text-blue-600 hover:underline"
                    >
                      View
                    </a>
                  </li>
                ))}
              </ul>
            </div>
          )}

          <div>
            <label className="block">
              <span className="sr-only">Choose document</span>
              <input
                type="file"
                accept=".pdf,.jpg,.jpeg,.png"
                onChange={handleDocumentUpload}
                className="block w-full text-sm text-gray-500 file:mr-4 file:py-2 file:px-4 file:rounded-lg file:border-0 file:text-sm file:font-semibold file:bg-blue-50 file:text-blue-700 hover:file:bg-blue-100"
              />
            </label>
          </div>

          {uploadDocumentMutation.isPending && (
            <div className="flex items-center text-sm text-gray-600">
              <div className="animate-spin rounded-full h-4 w-4 border-b-2 border-blue-600 mr-2" />
              Uploading document...
            </div>
          )}
        </div>
      </Card>
    </div>
  );
};
