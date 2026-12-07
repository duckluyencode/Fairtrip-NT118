import { Box, Card, CardContent, CardHeader, Typography } from '@mui/material';
import { useEffect, useState } from 'react';
import { Loading, Title, useNotify } from 'react-admin';
import { fetchStats, type Stats } from './dataProvider';

function StatCard({ label, value }: { label: string; value: string | number }) {
  return (
    <Card sx={{ flex: '1 1 180px' }}>
      <CardContent>
        <Typography color="text.secondary">{label}</Typography>
        <Typography variant="h4">{value}</Typography>
      </CardContent>
    </Card>
  );
}

/** Sign-ups per day as plain bars, so no chart library is needed. */
function NewUsersChart({ days }: { days: Stats['newUsers'] }) {
  const max = Math.max(1, ...days.map((d) => d.count));
  return (
    <Box
      role="img"
      aria-label={days.map((d) => `${d.date}: ${d.count}`).join(', ')}
      sx={{ display: 'flex', alignItems: 'flex-end', gap: 1, height: 200 }}
    >
      {days.map((d) => (
        <Box key={d.date} sx={{ flex: 1, textAlign: 'center' }}>
          <Typography variant="body2">{d.count}</Typography>
          <Box
            sx={{
              height: `${(d.count / max) * 150}px`,
              minHeight: 2,
              bgcolor: 'primary.main',
              borderRadius: 1,
            }}
          />
          <Typography variant="caption">{d.date.slice(5).split('-').reverse().join('/')}</Typography>
        </Box>
      ))}
    </Box>
  );
}

export function Dashboard() {
  const [stats, setStats] = useState<Stats | null>(null);
  const notify = useNotify();

  useEffect(() => {
    fetchStats()
      .then(setStats)
      .catch(() => notify('Không tải được thống kê', { type: 'error' }));
  }, [notify]);

  if (!stats) return <Loading />;
  return (
    <Box sx={{ display: 'flex', flexDirection: 'column', gap: 2, mt: 2 }}>
      <Title title="Thống kê" />
      <Box sx={{ display: 'flex', flexWrap: 'wrap', gap: 2 }}>
        <StatCard label="Người dùng" value={stats.users} />
        <StatCard label="Chuyến đi" value={stats.trips} />
        <StatCard label="Địa điểm" value={stats.places} />
        <StatCard
          label="Chuyến đã lập lộ trình"
          value={`${stats.plannedTrips} / ${stats.trips}`}
        />
      </Box>
      <Box sx={{ display: 'flex', flexWrap: 'wrap', gap: 2 }}>
        <Card sx={{ flex: '2 1 360px' }}>
          <CardHeader title="Người dùng mới 7 ngày gần nhất" />
          <CardContent>
            <NewUsersChart days={stats.newUsers} />
          </CardContent>
        </Card>
        <Card sx={{ flex: '1 1 280px' }}>
          <CardHeader title={'Được bình chọn "Muốn đi" nhiều nhất'} />
          <CardContent>
            {stats.topWanted.length === 0 ? (
              <Typography color="text.secondary">Chưa có phiếu bình chọn</Typography>
            ) : (
              <Box component="ol" sx={{ m: 0, pl: 3 }}>
                {stats.topWanted.map((p) => (
                  <li key={p.id}>
                    <Typography>
                      {p.name ?? `Địa điểm #${p.id}`}: {p.wantCount} phiếu
                    </Typography>
                  </li>
                ))}
              </Box>
            )}
          </CardContent>
        </Card>
      </Box>
    </Box>
  );
}
