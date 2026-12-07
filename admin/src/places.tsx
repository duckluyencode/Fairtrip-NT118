import {
  Button,
  Datagrid,
  DateField,
  Edit,
  EditButton,
  List,
  NumberField,
  NumberInput,
  SaveButton,
  SelectField,
  SimpleForm,
  TextField,
  TextInput,
  Toolbar,
  maxLength,
  minValue,
  required,
  useNotify,
  useRecordContext,
  useRefresh,
} from 'react-admin';
import { removePublishedPrice } from './dataProvider';

const priceSources = [
  { id: 'PUBLISHED', name: 'Công bố (chính thức)' },
  { id: 'PARTNER_API', name: 'Đối tác' },
  { id: 'GOOGLE_API', name: 'Google' },
  { id: 'ESTIMATED', name: 'Ước tính' },
];

const placeSources = [
  { id: 'GOOGLE', name: 'Google' },
  { id: 'CATALOG', name: 'Danh mục mẫu' },
];

const vnd = { style: 'currency', currency: 'VND' } as const;

export function PlaceList() {
  return (
    <List sort={{ field: 'id', order: 'DESC' }} perPage={25} exporter={false}>
      <Datagrid bulkActionButtons={false} rowClick="edit">
        <TextField source="id" />
        <SelectField source="source" label="Nguồn" choices={placeSources} />
        <TextField source="name" label="Tên (danh mục)" sortable={false} />
        <TextField source="googlePlaceId" label="Google place ID" sortable={false} />
        <NumberField source="priceMin" label="Giá từ" options={vnd} />
        <NumberField source="priceMax" label="Giá đến" options={vnd} sortable={false} />
        <SelectField source="priceSource" label="Nguồn giá" choices={priceSources} />
        <TextField source="priceProvider" label="Nhà cung cấp" sortable={false} />
        <DateField source="priceUpdatedAt" label="Cập nhật giá" showTime />
        <EditButton />
      </Datagrid>
    </List>
  );
}

function RemovePriceButton() {
  const record = useRecordContext();
  const notify = useNotify();
  const refresh = useRefresh();
  if (record?.priceSource !== 'PUBLISHED') return null;
  return (
    <Button
      label="Xóa giá công bố"
      color="error"
      onClick={async () => {
        if (!window.confirm('Xóa giá công bố? App sẽ quay lại giá ước tính.')) return;
        try {
          await removePublishedPrice(record.id);
          notify('Đã xóa giá công bố', { type: 'info' });
          refresh();
        } catch {
          notify('Không xóa được giá', { type: 'error' });
        }
      }}
    />
  );
}

function PriceToolbar() {
  return (
    <Toolbar sx={{ display: 'flex', justifyContent: 'space-between' }}>
      <SaveButton label="Lưu giá công bố" />
      <RemovePriceButton />
    </Toolbar>
  );
}

function validatePrice(values: Record<string, unknown>) {
  const min = values.priceMin as number | null;
  const max = values.priceMax as number | null;
  return min != null && max != null && max < min
    ? { priceMax: 'Giá đến phải lớn hơn hoặc bằng giá từ' }
    : {};
}

/** Places come from Google; only the published price can be changed here. */
export function PlaceEdit() {
  return (
    <Edit mutationMode="pessimistic" title="Giá công bố">
      <SimpleForm toolbar={<PriceToolbar />} validate={validatePrice}>
        <TextInput source="name" label="Tên địa điểm" disabled fullWidth />
        <TextInput source="googlePlaceId" label="Google place ID" disabled fullWidth />
        <SelectField source="priceSource" label="Nguồn giá hiện tại" choices={priceSources} />
        <NumberInput
          source="priceMin"
          label="Giá từ (VND/người)"
          validate={[required(), minValue(0)]}
          step={1000}
        />
        <NumberInput
          source="priceMax"
          label="Giá đến (VND/người, bằng giá từ nếu giá cố định)"
          validate={[required(), minValue(0)]}
          step={1000}
        />
        <TextInput
          source="priceProvider"
          label="Nhà cung cấp giá"
          validate={[required(), maxLength(100)]}
          fullWidth
        />
      </SimpleForm>
    </Edit>
  );
}
