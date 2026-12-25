import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { activitiesApi } from '@/lib/api';
import { Card, CardHeader, CardTitle } from '@/components/ui/Card';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { Textarea } from '@/components/ui/Textarea';
import { Select } from '@/components/ui/Select';
import {
  activityBasicInfoSchema,
  activityDetailsSchema,
  activityPricingSchema,
  activityPoliciesSchema,
  type ActivityBasicInfoFormData,
  type ActivityDetailsFormData,
  type ActivityPricingFormData,
  type ActivityPoliciesFormData,
} from '@/lib/validation/schemas';
import { ChevronRight, ChevronLeft, Check } from 'lucide-react';
import type { CreateActivityDTO, GroupDiscount } from '@/types';

type StepData = {
  basicInfo?: ActivityBasicInfoFormData;
  details?: ActivityDetailsFormData;
  pricing?: ActivityPricingFormData;
  policies?: ActivityPoliciesFormData;
};

export const CreateActivityPage: React.FC = () => {
  const [currentStep, setCurrentStep] = useState(1);
  const [stepData, setStepData] = useState<StepData>({});
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const createActivityMutation = useMutation({
    mutationFn: activitiesApi.create,
    onSuccess: (data) => {
      queryClient.invalidateQueries({ queryKey: ['activities'] });
      navigate(`/activities/${data.id}`);
    },
  });

  const handleStepComplete = (data: Partial<StepData>) => {
    setStepData((prev) => ({ ...prev, ...data }));
    if (currentStep < 5) {
      setCurrentStep((prev) => prev + 1);
    } else {
      handleSubmit();
    }
  };

  const handleSubmit = () => {
    const activityData: CreateActivityDTO = {
      title: stepData.basicInfo!.title,
      description: stepData.basicInfo!.description,
      category: stepData.basicInfo!.category,
      destination: stepData.basicInfo!.destination,
      duration: stepData.details!.duration,
      durationUnit: stepData.details!.durationUnit,
      languages: stepData.details!.languages,
      requirements: stepData.details!.requirements,
      minCapacity: stepData.details!.minCapacity,
      maxCapacity: stepData.details!.maxCapacity,
      price: stepData.pricing!.price,
      currency: stepData.pricing!.currency,
      groupDiscounts: stepData.pricing!.groupDiscounts,
      cancellationPolicy: stepData.policies!.cancellationPolicy,
      refundPolicy: stepData.policies!.refundPolicy,
    };

    createActivityMutation.mutate(activityData);
  };

  const steps = [
    { number: 1, title: 'Basic Info', component: Step1BasicInfo },
    { number: 2, title: 'Details', component: Step2Details },
    { number: 3, title: 'Pricing', component: Step3Pricing },
    { number: 4, title: 'Policies', component: Step4Policies },
    { number: 5, title: 'Review', component: Step5Review },
  ];

  const CurrentStepComponent = steps[currentStep - 1].component;

  return (
    <div className="max-w-4xl mx-auto space-y-6">
      <h1 className="text-3xl font-bold text-gray-900">Create New Activity</h1>

      {/* Progress Steps */}
      <Card>
        <div className="flex items-center justify-between">
          {steps.map((step, index) => (
            <React.Fragment key={step.number}>
              <div className="flex flex-col items-center">
                <div
                  className={`w-10 h-10 rounded-full flex items-center justify-center font-semibold ${
                    step.number === currentStep
                      ? 'bg-blue-600 text-white'
                      : step.number < currentStep
                      ? 'bg-green-600 text-white'
                      : 'bg-gray-200 text-gray-600'
                  }`}
                >
                  {step.number < currentStep ? (
                    <Check className="w-5 h-5" />
                  ) : (
                    step.number
                  )}
                </div>
                <span className="mt-2 text-xs font-medium text-gray-600">
                  {step.title}
                </span>
              </div>
              {index < steps.length - 1 && (
                <div
                  className={`flex-1 h-1 mx-4 ${
                    step.number < currentStep ? 'bg-green-600' : 'bg-gray-200'
                  }`}
                />
              )}
            </React.Fragment>
          ))}
        </div>
      </Card>

      {/* Step Content */}
      <CurrentStepComponent
        data={stepData}
        onNext={handleStepComplete}
        onBack={() => setCurrentStep((prev) => prev - 1)}
        isFirstStep={currentStep === 1}
        isLastStep={currentStep === 5}
        isLoading={createActivityMutation.isPending}
      />
    </div>
  );
};

// Step Components
interface StepProps {
  data: StepData;
  onNext: (data: Partial<StepData>) => void;
  onBack: () => void;
  isFirstStep: boolean;
  isLastStep: boolean;
  isLoading?: boolean;
}

const Step1BasicInfo: React.FC<StepProps> = ({ data, onNext, isFirstStep }) => {
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<ActivityBasicInfoFormData>({
    resolver: zodResolver(activityBasicInfoSchema),
    defaultValues: data.basicInfo,
  });

  return (
    <Card>
      <CardHeader>
        <CardTitle>Basic Information</CardTitle>
      </CardHeader>
      <form
        onSubmit={handleSubmit((formData) => onNext({ basicInfo: formData }))}
        className="space-y-4"
      >
        <Input
          label="Activity Title"
          {...register('title')}
          error={errors.title?.message}
          required
        />
        <Textarea
          label="Description"
          {...register('description')}
          error={errors.description?.message}
          rows={6}
          required
        />
        <Select
          label="Category"
          {...register('category')}
          error={errors.category?.message}
          options={[
            { value: '', label: 'Select a category' },
            { value: 'ADVENTURE', label: 'Adventure' },
            { value: 'CULTURE', label: 'Culture' },
            { value: 'NATURE', label: 'Nature' },
            { value: 'FOOD', label: 'Food & Dining' },
            { value: 'RELAXATION', label: 'Relaxation' },
          ]}
          required
        />
        <Input
          label="Destination"
          {...register('destination')}
          error={errors.destination?.message}
          required
        />
        <div className="flex justify-between pt-4">
          <div>{!isFirstStep && <Button type="button">Back</Button>}</div>
          <Button type="submit">
            Next
            <ChevronRight className="w-4 h-4 ml-2" />
          </Button>
        </div>
      </form>
    </Card>
  );
};

const Step2Details: React.FC<StepProps> = ({ data, onNext, onBack }) => {
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<ActivityDetailsFormData>({
    resolver: zodResolver(activityDetailsSchema),
    defaultValues: data.details,
  });

  return (
    <Card>
      <CardHeader>
        <CardTitle>Activity Details</CardTitle>
      </CardHeader>
      <form
        onSubmit={handleSubmit((formData) => onNext({ details: formData }))}
        className="space-y-4"
      >
        <div className="grid grid-cols-2 gap-4">
          <Input
            label="Duration"
            type="number"
            {...register('duration', { valueAsNumber: true })}
            error={errors.duration?.message}
            required
          />
          <Select
            label="Duration Unit"
            {...register('durationUnit')}
            error={errors.durationUnit?.message}
            options={[
              { value: 'HOURS', label: 'Hours' },
              { value: 'DAYS', label: 'Days' },
            ]}
            required
          />
        </div>
        <Input
          label="Languages (comma separated)"
          {...register('languages')}
          error={errors.languages?.message}
          placeholder="English, French, Arabic"
          required
        />
        <Textarea
          label="Requirements"
          {...register('requirements')}
          error={errors.requirements?.message}
          rows={3}
        />
        <div className="grid grid-cols-2 gap-4">
          <Input
            label="Minimum Capacity"
            type="number"
            {...register('minCapacity', { valueAsNumber: true })}
            error={errors.minCapacity?.message}
            required
          />
          <Input
            label="Maximum Capacity"
            type="number"
            {...register('maxCapacity', { valueAsNumber: true })}
            error={errors.maxCapacity?.message}
            required
          />
        </div>
        <div className="flex justify-between pt-4">
          <Button type="button" variant="outline" onClick={onBack}>
            <ChevronLeft className="w-4 h-4 mr-2" />
            Back
          </Button>
          <Button type="submit">
            Next
            <ChevronRight className="w-4 h-4 ml-2" />
          </Button>
        </div>
      </form>
    </Card>
  );
};

const Step3Pricing: React.FC<StepProps> = ({ data, onNext, onBack }) => {
  const [groupDiscounts, setGroupDiscounts] = useState<GroupDiscount[]>(
    data.pricing?.groupDiscounts || []
  );

  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<ActivityPricingFormData>({
    resolver: zodResolver(activityPricingSchema),
    defaultValues: data.pricing,
  });

  const addDiscount = () => {
    setGroupDiscounts([
      ...groupDiscounts,
      { minParticipants: 2, discountPercent: 0 },
    ]);
  };

  const removeDiscount = (index: number) => {
    setGroupDiscounts(groupDiscounts.filter((_, i) => i !== index));
  };

  return (
    <Card>
      <CardHeader>
        <CardTitle>Pricing</CardTitle>
      </CardHeader>
      <form
        onSubmit={handleSubmit((formData) =>
          onNext({ pricing: { ...formData, groupDiscounts } })
        )}
        className="space-y-4"
      >
        <div className="grid grid-cols-2 gap-4">
          <Input
            label="Price"
            type="number"
            step="0.01"
            {...register('price', { valueAsNumber: true })}
            error={errors.price?.message}
            required
          />
          <Select
            label="Currency"
            {...register('currency')}
            error={errors.currency?.message}
            options={[
              { value: 'TND', label: 'TND - Tunisian Dinar' },
              { value: 'EUR', label: 'EUR - Euro' },
              { value: 'USD', label: 'USD - US Dollar' },
            ]}
            required
          />
        </div>

        <div>
          <label className="block text-sm font-medium text-gray-700 mb-2">
            Group Discounts
          </label>
          <div className="space-y-2">
            {groupDiscounts.map((discount, index) => (
              <div key={index} className="flex items-center gap-2">
                <Input
                  type="number"
                  value={discount.minParticipants}
                  onChange={(e) => {
                    const newDiscounts = [...groupDiscounts];
                    newDiscounts[index].minParticipants = parseInt(
                      e.target.value
                    );
                    setGroupDiscounts(newDiscounts);
                  }}
                  placeholder="Min participants"
                />
                <Input
                  type="number"
                  value={discount.discountPercent}
                  onChange={(e) => {
                    const newDiscounts = [...groupDiscounts];
                    newDiscounts[index].discountPercent = parseInt(
                      e.target.value
                    );
                    setGroupDiscounts(newDiscounts);
                  }}
                  placeholder="Discount %"
                />
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() => removeDiscount(index)}
                >
                  Remove
                </Button>
              </div>
            ))}
            <Button type="button" variant="outline" onClick={addDiscount}>
              Add Discount
            </Button>
          </div>
        </div>

        <div className="flex justify-between pt-4">
          <Button type="button" variant="outline" onClick={onBack}>
            <ChevronLeft className="w-4 h-4 mr-2" />
            Back
          </Button>
          <Button type="submit">
            Next
            <ChevronRight className="w-4 h-4 ml-2" />
          </Button>
        </div>
      </form>
    </Card>
  );
};

const Step4Policies: React.FC<StepProps> = ({ data, onNext, onBack }) => {
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<ActivityPoliciesFormData>({
    resolver: zodResolver(activityPoliciesSchema),
    defaultValues: data.policies,
  });

  return (
    <Card>
      <CardHeader>
        <CardTitle>Policies</CardTitle>
      </CardHeader>
      <form
        onSubmit={handleSubmit((formData) => onNext({ policies: formData }))}
        className="space-y-4"
      >
        <Textarea
          label="Cancellation Policy"
          {...register('cancellationPolicy')}
          error={errors.cancellationPolicy?.message}
          rows={4}
          required
        />
        <Textarea
          label="Refund Policy"
          {...register('refundPolicy')}
          error={errors.refundPolicy?.message}
          rows={4}
          required
        />
        <div className="flex justify-between pt-4">
          <Button type="button" variant="outline" onClick={onBack}>
            <ChevronLeft className="w-4 h-4 mr-2" />
            Back
          </Button>
          <Button type="submit">
            Next
            <ChevronRight className="w-4 h-4 ml-2" />
          </Button>
        </div>
      </form>
    </Card>
  );
};

const Step5Review: React.FC<StepProps> = ({
  data,
  onNext,
  onBack,
  isLoading,
}) => {
  return (
    <Card>
      <CardHeader>
        <CardTitle>Review & Submit</CardTitle>
      </CardHeader>
      <div className="space-y-6">
        <div>
          <h4 className="font-semibold text-gray-900 mb-2">Basic Information</h4>
          <dl className="grid grid-cols-2 gap-4">
            <div>
              <dt className="text-sm text-gray-600">Title</dt>
              <dd className="font-medium">{data.basicInfo?.title}</dd>
            </div>
            <div>
              <dt className="text-sm text-gray-600">Category</dt>
              <dd className="font-medium">{data.basicInfo?.category}</dd>
            </div>
            <div className="col-span-2">
              <dt className="text-sm text-gray-600">Description</dt>
              <dd className="font-medium">{data.basicInfo?.description}</dd>
            </div>
          </dl>
        </div>

        <div>
          <h4 className="font-semibold text-gray-900 mb-2">Details</h4>
          <dl className="grid grid-cols-2 gap-4">
            <div>
              <dt className="text-sm text-gray-600">Duration</dt>
              <dd className="font-medium">
                {data.details?.duration} {data.details?.durationUnit}
              </dd>
            </div>
            <div>
              <dt className="text-sm text-gray-600">Capacity</dt>
              <dd className="font-medium">
                {data.details?.minCapacity} - {data.details?.maxCapacity}
              </dd>
            </div>
          </dl>
        </div>

        <div>
          <h4 className="font-semibold text-gray-900 mb-2">Pricing</h4>
          <dl className="grid grid-cols-2 gap-4">
            <div>
              <dt className="text-sm text-gray-600">Price</dt>
              <dd className="font-medium">
                {data.pricing?.price} {data.pricing?.currency}
              </dd>
            </div>
          </dl>
        </div>

        <div className="flex justify-between pt-4">
          <Button type="button" variant="outline" onClick={onBack}>
            <ChevronLeft className="w-4 h-4 mr-2" />
            Back
          </Button>
          <Button
            onClick={() => onNext({})}
            loading={isLoading}
            disabled={isLoading}
          >
            <Check className="w-4 h-4 mr-2" />
            Create Activity
          </Button>
        </div>
      </div>
    </Card>
  );
};
