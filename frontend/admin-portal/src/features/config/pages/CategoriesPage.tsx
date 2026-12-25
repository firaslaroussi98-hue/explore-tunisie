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
import { Category } from '@/types';
import { Plus, Edit, Trash2 } from 'lucide-react';

export function CategoriesPage() {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const [showModal, setShowModal] = useState(false);
  const [editingCategory, setEditingCategory] = useState<Category | null>(null);
  const [formData, setFormData] = useState({
    nameEn: '',
    nameAr: '',
    nameFr: '',
    slug: '',
    icon: '',
    active: true,
    displayOrder: 0,
  });

  const { data: categories, isLoading } = useQuery({
    queryKey: ['categories'],
    queryFn: () => referenceDataApi.getCategories(),
  });

  const createMutation = useMutation({
    mutationFn: referenceDataApi.createCategory,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['categories'] });
      closeModal();
    },
  });

  const updateMutation = useMutation({
    mutationFn: ({ id, data }: { id: string; data: Partial<Category> }) =>
      referenceDataApi.updateCategory(id, data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['categories'] });
      closeModal();
    },
  });

  const deleteMutation = useMutation({
    mutationFn: referenceDataApi.deleteCategory,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['categories'] });
    },
  });

  const openCreateModal = () => {
    setEditingCategory(null);
    setFormData({
      nameEn: '',
      nameAr: '',
      nameFr: '',
      slug: '',
      icon: '',
      active: true,
      displayOrder: 0,
    });
    setShowModal(true);
  };

  const openEditModal = (category: Category) => {
    setEditingCategory(category);
    setFormData({
      nameEn: category.nameEn,
      nameAr: category.nameAr,
      nameFr: category.nameFr,
      slug: category.slug,
      icon: category.icon || '',
      active: category.active,
      displayOrder: category.displayOrder,
    });
    setShowModal(true);
  };

  const closeModal = () => {
    setShowModal(false);
    setEditingCategory(null);
    setFormData({
      nameEn: '',
      nameAr: '',
      nameFr: '',
      slug: '',
      icon: '',
      active: true,
      displayOrder: 0,
    });
  };

  const handleSubmit = () => {
    if (editingCategory) {
      updateMutation.mutate({ id: editingCategory.id, data: formData });
    } else {
      createMutation.mutate(formData);
    }
  };

  const columns = [
    {
      key: 'displayOrder',
      header: 'Order',
      render: (category: Category) => category.displayOrder,
    },
    {
      key: 'nameEn',
      header: 'Name (EN)',
      render: (category: Category) => (
        <div>
          <div style={{ fontWeight: '500' }}>{category.nameEn}</div>
          <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
            {category.slug}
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
      key: 'active',
      header: 'Status',
      render: (category: Category) => (
        <Badge variant={category.active ? 'success' : 'danger'}>
          {category.active ? 'Active' : 'Inactive'}
        </Badge>
      ),
    },
    {
      key: 'actions',
      header: 'Actions',
      render: (category: Category) => (
        <div style={{ display: 'flex', gap: '8px' }}>
          <Button
            variant="secondary"
            onClick={() => openEditModal(category)}
            style={{ padding: '6px 12px' }}
          >
            <Edit size={16} />
          </Button>
          <Button
            variant="danger"
            onClick={() => {
              if (confirm('Are you sure you want to delete this category?')) {
                deleteMutation.mutate(category.id);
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
          {t('nav.categories')}
        </h1>
        <Button variant="primary" onClick={openCreateModal}>
          <Plus size={18} style={{ marginRight: '8px' }} />
          Add Category
        </Button>
      </div>

      <Card>
        {isLoading ? (
          <div style={{ padding: '40px', textAlign: 'center' }}>
            {t('common.loading')}
          </div>
        ) : categories && categories.length > 0 ? (
          <Table columns={columns} data={categories} />
        ) : (
          <div style={{ padding: '40px', textAlign: 'center' }}>
            {t('common.noData')}
          </div>
        )}
      </Card>

      <Modal
        isOpen={showModal}
        onClose={closeModal}
        title={editingCategory ? 'Edit Category' : 'Add Category'}
        footer={
          <>
            <Button variant="secondary" onClick={closeModal}>
              Cancel
            </Button>
            <Button variant="primary" onClick={handleSubmit}>
              {editingCategory ? 'Update' : 'Create'}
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
            placeholder="category-slug"
          />
          <Input
            type="text"
            value={formData.icon}
            onChange={(e) => setFormData({ ...formData, icon: e.target.value })}
            label="Icon (optional)"
            placeholder="icon-name"
          />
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
