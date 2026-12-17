pipeline {
    agent any

    options {
        skipStagesAfterUnstable()
        disableConcurrentBuilds()
        skipDefaultCheckout()
    }

    stages {
        stage('Checkout') {
            steps {
                script {
                    def isGitAvailable = bat(
                        script = 'git --version'
                        returnStatus = true
                    )
                    if(isGitAvailable == 0) {
                        echo "Git available"
                    } else {
                        unstable("Git is not available in this system")
                    }
                }
                checkout scm
                sh '''
                  set +x
                  echo "===================================="
                  echo " GIT INFORMATION"
                  echo "===================================="
                  echo "Commit ID     : "
                  echo "Short ID      : "
                  echo "Author        : "
                  echo "Commit Message: "
                  ====================================
                '''
            }
        }
    }
    post {
        cleanup {
            deleteDir()
        }
    }
}
