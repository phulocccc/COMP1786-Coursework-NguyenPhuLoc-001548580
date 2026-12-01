import { requireChatGPTUser } from "./chatgpt-auth";
import CloudDashboard from "./cloud-dashboard";
export const dynamic = "force-dynamic";
export default async function Page() {
  await requireChatGPTUser("/");
  return <CloudDashboard />;
}
