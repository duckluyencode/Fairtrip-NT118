import { Admin, Resource } from 'react-admin';
import { authProvider } from './authProvider';
import { Dashboard } from './Dashboard';
import { dataProvider } from './dataProvider';
import { i18nProvider } from './i18n';
import { PlaceEdit, PlaceList } from './places';
import { TripList } from './trips';
import { UserList } from './users';

export function App() {
  return (
    <Admin
      title="TripFair Admin"
      dashboard={Dashboard}
      authProvider={authProvider}
      dataProvider={dataProvider}
      i18nProvider={i18nProvider}
      requireAuth
    >
      <Resource name="places" options={{ label: 'Địa điểm' }} list={PlaceList} edit={PlaceEdit} />
      <Resource name="users" options={{ label: 'Người dùng' }} list={UserList} />
      <Resource name="trips" options={{ label: 'Chuyến đi' }} list={TripList} />
    </Admin>
  );
}
