import FinverseLayout from '../../components/finverse/FinverseLayout';
import { Construction } from 'lucide-react';

export default function DashboardPage() {
  return (
    <FinverseLayout>
      <div className="flex flex-col items-center justify-center py-20 text-gray-400 gap-3">
        <Construction size={40} />
        <p className="text-lg font-medium">Tổng quan</p>
        <p className="text-sm">Màn hình Dashboard sẽ được xây dựng trong Giai đoạn 3</p>
      </div>
    </FinverseLayout>
  );
}
