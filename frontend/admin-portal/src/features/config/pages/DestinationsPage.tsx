import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { Card } from '@/components/ui/Card';
import { Table } from '@/components/ui/Table';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Modal } from '@/components/ui/Modal';
import { Input } from '@/components/ui/Input';
import { referenceDataApi } from '@/lib/api';
import { Destination } from '@/types';
import { Plus, Edit, Trash2 } from 'lucide-react';

export function DestinationsPage() {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const [showModal, setShowModal] = useState(false);
  const [editingDestination, setEditingDestination] = useState<Destination | null>(null);
  const [formData, setFormData] = useState({
    nameEn: '',
    nameAr: '',
    nameFr: '',
    slug: '',
    region: '',
    latitude: 0,
    longitude: 0,
    active: true,
    displayOrder: 0,
  });

  const { data: destinations, isLoading } = useQuery({
    queryKey: ['destinations'],
    queryFn: () => referenceDataApi.getDestinations(),
  });

  const createMutation = useMutation({
    mutationFn: referenceDataApi.createDestination,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['destinations'] });
      closeModal();
    },
  });

  const updateMutation = useMutation({
    mutationFn: ({ id, data }: { id: string; data: Partial<Destination> }) =>
      referenceDataApi.updateDestination(id, data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['destinations'] });
      closeModal();
    },
  });

  const deleteMutation = useMutation({
    mutationFn: referenceDataApi.deleteDestination,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['destinations'] });
    },
  });

  const openCreateModal = () => {
    setEditingDestination(null);
    setFormData({
      nameEn: '',
      nameAr: '',
      nameFr: '',
      slug: '',
      region: '',
      latitude: 0,
      longitude: 0,
      active: true,
      displayOrder: 0,
    });
    setShowModal(true);
  };

  const openEditModal = (destination: Destination) => {
    setEditingDestination(destination);
    setFormData({
      nameEn: destination.nameEn,
      nameAr: destination.nameAr,
      nameFr: destination.nameFr,
      slug: destination.slug,
      region: destination.region,
      latitude: destination.latitude,
      longitude: destination.longitude,
      active: destination.active,
      displayOrder: destination.displayOrder,
    });
    setShowModal(true);
  };

  const closeModal = () => {
    setShowModal(false);
    setEditingDestination(null);
    setFormData({
      nameEn: '',
      nameAr: '',
      nameFr: '',
      slug: '',
      region: '',
      latitude: 0,
      longitude: 0,
      active: true,
      displayOrder: 0,
    });
  };

  const handleSubmit = () => {
    if (editingDestination) {
      updateMutation.mutate({ id: editingDestination.id, data: formData });
    } else {
      createMutation.mutate(formData);
    }
  };

  const columns = [
    {
      key: 'displayOrder',
      header: 'Order',
      render: (destination: Destination) => destination.displayOrder,
    },
    {
      key: 'nameEn',
      header: 'Name (EN)',
      render: (destination: Destination) => (
        <div>
          <div style={{ fontWeight: '500' }}>{destination.nameEn}</div>
          <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
            {destination.slug}
          </div>
        </div>
      ),
    },
    {
      key: 'nameAr',
      header: 'Name (AR)',
    },
    {
      key: 'nameFr',
      header: 'Name (FR)',
    },
    {
      key: 'region',
      header: 'Region',
    },
    {
      key: 'active',
      header: 'Status',
      render: (destination: Destination) => (
        <Badge variant={destination.active ? 'success' : 'danger'}>
          {destination.active ? 'Active' : 'Inactive'}
        </Badge>
      ),
    },
    {
      key: 'actions',
      header: 'Actions',
      render: (destination: Destination) => (
        <div style={{ display: 'flex', gap: '8px' }}>
          <Button
            variant="secondary"
            onClick={() => openEditModal(destination)}
            style={{ padding: '6px 12px' }}
          >
            <Edit size={16} />
          </Button>
          <Button
            variant="danger"
            onClick={() => {
              if (confirm('Are you sure you want to delete this destination?')) {
                deleteMutation.mutate(destination.id);
              }
            }}
            style={{ padding: '6px 12px' }}
          >
            <Trash2 size={16} />
          </Button>
        </div>
      ),
    },
  ];

  return (
    <div>
      <div
        style={{
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          marginBottom: '24px',
        }}
      >
        <h1 style={{ fontSize: '28px', fontWeight: '600' }}>
          {t('nav.destinations')}
        </h1>
        <Button variant="primary" onClick={openCreateModal}>
          <Plus size={18} style={{ marginRight: '8px' }} />
          Add Destination
        </Button>
      </div>

      <Card>
        {isLoading ? (
          <div style={{ padding: '40px', textAlign: 'center' }}>
            {t('common.loading')}
          </div>
        ) : destinations && destinations.length > 0 ? (
          <Table columns={columns} data={destinations} />
        ) : (
          <div style={{ padding: '40px', textAlign: 'center' }}>
            {t('common.noData')}
          </div>
        )}
      </Card>

      <Modal
        isOpen={showModal}
        onClose={closeModal}
        title={editingDestination ? 'Edit Destination' : 'Add Destination'}
        footer={
          <>
            <Button variant="secondary" onClick={closeModal}>
              Cancel
            </Button>
            <Button variant="primary" onClick={handleSubmit}>
              {editingDestination ? 'Update' : 'Create'}
            </Button>
          </>
        }
      >
        <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
          <Input
            type="text"
            value={formData.nameEn}
            onChange={(e) => setFormData({ ...formData, nameEn: e.target.value })}
            label="Name (English)"
            placeholder="Enter English name"
          />
          <Input
            type="text"
            value={formData.nameAr}
            onChange={(e) => setFormData({ ...formData, nameAr: e.target.value })}
            label="Name (Arabic)"
            placeholder="Enter Arabic name"
          />
          <Input
            type="text"
            value={formData.nameFr}
            onChange={(e) => setFormData({ ...formData, nameFr: e.target.value })}
            label="Name (French)"
            placeholder="Enter French name"
          />
          <Input
            type="text"
            value={formData.slug}
            onChange={(e) => setFormData({ ...formData, slug: e.target.value })}
            label="Slug"
            placeholder="destination-slug"
          />
          <Input
            type="text"
            value={formData.region}
            onChange={(e) => setFormData({ ...formData, region: e.target.value })}
            label="Region"
            placeholder="North, South, Center, etc."
          />
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '12px' }}>
            <Input
              type="number"
              value={formData.latitude}
              onChange={(e) =>
                setFormData({ ...formData, latitude: parseFloat(e.target.value) })
              }
              label="Latitude"
              placeholder="36.8065"
            />
            <Input
              type="number"
              value={formData.longitude}
              onChange={(e) =>
                setFormData({ ...formData, longitude: parseFloat(e.target.value) })
              }
              label="Longitude"
              placeholder="10.1815"
            />
          </div>
          <Input
            type="number"
            value={formData.displayOrder}
            onChange={(e) =>
              setFormData({ ...formData, displayOrder: parseInt(e.target.value) })
            }
            label="Display Order"
          />
          <label style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
            <input
              type="checkbox"
              checked={formData.active}
              onChange={(e) => setFormData({ ...formData, active: e.target.checked })}
            />
            <span style={{ fontSize: '14px' }}>Active</span>
          </label>
        </div>
      </Modal>
    </div>
  );
}
