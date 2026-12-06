export default function QuestsPanel({ quests, inPenaltyZone, onCompleteQuest }) {
  const completedCount = quests.filter(q => q.completed).length;

  return (
    <section id="tour-quests" className='quests-panel'>
      <div className='quests-header'>
        <h2>Daily Quests</h2>
        <span className='quests-count'>
          {completedCount} / {quests.length} COMPLETED
        </span>
      </div>

      {inPenaltyZone && (
        <div className='penalty-zone-alert' role='alert'>
          <span className='penalty-alert-badge'>! PENALTY ZONE ACTIVE</span>
          <p>
            You failed to complete yesterday&apos;s daily directive. Complete the Penalty Quest below to clear your status.
          </p>
        </div>
      )}

      <div className='quests-list'>
        {quests.map((quest) => {
          const isPenalty = quest.category === 'PENALTY';
          return (
            <article
              className={`quest-card ${quest.completed ? 'completed' : ''} ${isPenalty ? 'penalty-quest' : ''}`}
              key={quest.id}
            >
              <div className='quest-info'>
                <p className='quest-category'>{quest.category}</p>
                <h3>{quest.title}</h3>
              </div>

              <div className='quest-actions'>
                <span className='quest-reward'>+{quest.xp} XP</span>
                <button
                  className='quest-btn'
                  onClick={() => onCompleteQuest(quest.id)}
                  disabled={quest.completed}
                >
                  {quest.completed ? 'CLAIMED' : 'COMPLETE'}
                </button>
              </div>
            </article>
          );
        })}
      </div>
    </section>
  );
}