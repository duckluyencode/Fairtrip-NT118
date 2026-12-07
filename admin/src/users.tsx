import { BooleanField, Datagrid, DateField, EmailField, List, SelectField, TextField } from 'react-admin';

const roles = [
  { id: 'USER', name: 'Người dùng' },
  { id: 'ADMIN', name: 'Admin' },
];

/** Read only: accounts are managed by their owners in the app. */
export function UserList() {
  return (
    <List sort={{ field: 'id', order: 'DESC' }} perPage={25} exporter={false}>
      <Datagrid bulkActionButtons={false} rowClick={false}>
        <TextField source="id" />
        <TextField source="fullName" label="Họ tên" />
        <EmailField source="email" label="Email" />
        <TextField source="phone" label="Số điện thoại" sortable={false} />
        <SelectField source="role" label="Vai trò" choices={roles} />
        <BooleanField source="verified" label="Đã xác minh" sortable={false} />
        <BooleanField source="googleLinked" label="Google" sortable={false} />
        <DateField source="createdAt" label="Ngày tạo" showTime />
      </Datagrid>
    </List>
  );
}
