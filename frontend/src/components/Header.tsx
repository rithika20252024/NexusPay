import React from 'react';
import { Zap } from 'lucide-react';

export type ActiveTab = 'checkout' | 'mrm' | 'telemetry' | 'stress' | 'ledger' | 'schema' | 'observability';

interface HeaderProps {
  activeTab: ActiveTab;
  setActiveTab: (tab: ActiveTab) => void;
}

const tabs: [ActiveTab, string][] = [
  ['checkout', '💳 Payment Console'],
  ['mrm', '🧠 MRM AI Risk'],
  ['telemetry', '⚡ Latency Profiler'],
  ['stress', '🔥 4.3k RPS Load Test'],
  ['ledger', '📊 Double-Entry Ledger'],
  ['observability', '📈 Observability & OpenShift'],
];

export const Header: React.FC<HeaderProps> = ({ activeTab, setActiveTab }) => (
  <header className="border-b border-gray-200 bg-white/90 backdrop-blur sticky top-0 z-50">
    <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
      <div className="flex items-center justify-between h-16">
        <div className="flex items-center space-x-3">
          <div className="w-10 h-10 rounded-xl bg-gradient-to-tr from-indigo-600 via-indigo-500 to-emerald-400 flex items-center justify-center shadow-lg shadow-indigo-500/20">
            <Zap className="w-5 h-5 text-white" />
          </div>
          <div>
            <div className="flex items-center space-x-2">
              <span className="text-xl font-bold tracking-tight text-slate-900">Nexus<span className="text-indigo-600">Pay</span></span>
              <span className="text-xs px-2 py-0.5 rounded-full font-mono bg-emerald-50 text-emerald-700 border border-emerald-200 flex items-center gap-1">
                <span className="w-1.5 h-1.5 rounded-full bg-emerald-500 animate-pulse"></span>
                Spring Boot 3 + React 19
              </span>
            </div>
            <p className="text-xs text-slate-500">Enterprise Double-Entry Ledger &amp; MRM AI Risk Platform</p>
          </div>
        </div>
        <nav className="flex space-x-1">
          {tabs.map(([tab, label]) => (
            <button key={tab} onClick={() => setActiveTab(tab)} className={'px-3 py-1.5 rounded-lg text-xs font-semibold transition-all ' + (activeTab === tab ? 'bg-indigo-600 text-white shadow-sm' : 'text-slate-600 hover:text-slate-900 hover:bg-slate-100')}>
              {label}
            </button>
          ))}
        </nav>
      </div>
    </div>
  </header>
);
