import {
  Datagrid,
  DateField,
  DeleteWithConfirmButton,
  List,
  NumberField,
  SelectField,
  TextField,
} from 'react-admin';

const types = [
  { id: 'SOLO', name: 'Một mình' },
  { id: 'GROUP', name: 'Nhóm' },
];

const statuses = [
  { id: 'DRAFT', name: 'Chưa lập lộ trình' },
  { id: 'PLANNED', name: 'Đã lập lộ trình' },
];

export function TripList() {
  return (
    <List sort={{ field: 'id', order: 'DESC' }} perPage={25} exporter={false}>
      <Datagrid bulkActionButtons={false} rowClick={false}>
        <TextField source="id" />
        <SelectField source="type" label="Loại" choices={types} sortable={false} />
        <TextField source="name" label="Tên nhóm" sortable={false} />
        <TextField source="city" label="Thành phố" />
        <SelectField source="status" label="Trạng thái" choices={statuses} />
        <DateField source="startDate" label="Từ ngày" />
        <DateField source="endDate" label="Đến ngày" sortable={false} />
        <TextField source="ownerName" label="Chủ chuyến" sortable={false} />
        <NumberField source="memberCount" label="Thành viên" sortable={false} />
        <DateField source="createdAt" label="Ngày tạo" showTime />
        <DeleteWithConfirmButton
          mutationMode="pessimistic"
          confirmTitle="Xóa chuyến đi?"
          confirmContent="Thành viên, phiếu bình chọn và lộ trình của chuyến cũng bị xóa. Không hoàn tác được."
        />
      </Datagrid>
    </List>
  );
}
